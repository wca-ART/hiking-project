package com.hiking.afw.service;

import com.hiking.afw.dto.LoginRequest;
import com.hiking.afw.dto.PrivacyUpdateRequest;
import com.hiking.afw.dto.RegisterRequest;
import com.hiking.afw.dto.TokenResponse;
import com.hiking.afw.entity.AppUser;
import com.hiking.afw.repository.AppUserRepository;
import com.hiking.afw.security.JwtService;
import com.hiking.afw.vo.MeVO;
import com.hiking.common.BizException;
import com.hiking.common.Constants;
import com.hiking.common.ErrorCodes;
import com.hiking.common.crypto.AesGcmCipher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * 注册 / 登录 / 刷新 token / 个人信息。
 * 登录失败 5 次锁定 15 分钟（params.md）。
 */
@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;
    private final AesGcmCipher cipher;

    public AuthService(AppUserRepository users,
                       PasswordEncoder encoder,
                       JwtService jwtService,
                       AesGcmCipher cipher) {
        this.users = users;
        this.encoder = encoder;
        this.jwtService = jwtService;
        this.cipher = cipher;
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        if (users.existsByUsername(req.getUsername())) {
            throw BizException.conflict("用户名已被占用");
        }
        if (req.getPassword().length() < Constants.PASSWORD_MIN_LEN) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "密码至少 " + Constants.PASSWORD_MIN_LEN + " 位");
        }
        AppUser user = new AppUser();
        user.setUsername(req.getUsername());
        user.setPasswordHash(encoder.encode(req.getPassword()));
        user.setRole("USER");
        user.setRealName(req.getRealName());
        user.setIdCardEnc(cipher.encrypt(req.getIdCard()));
        user.setPhone(req.getPhone());
        user.setEmergencyContactName(req.getEmergencyContactName());
        user.setEmergencyContactPhone(req.getEmergencyContactPhone());
        user.setPrivacyScope("ADMIN");
        user.setEnabled(Boolean.TRUE);
        user = users.save(user);
        return tokens(user);
    }

    @Transactional
    public TokenResponse login(LoginRequest req, boolean adminOnly) {
        AppUser user = users.findByUsername(req.getUsername())
                .orElseThrow(() -> new BizException(ErrorCodes.BAD_REQUEST, "用户名或密码不正确"));

        if (Boolean.FALSE.equals(user.getEnabled())) {
            throw new BizException(ErrorCodes.FORBIDDEN, "账号已被停用，请联系管理员");
        }
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
            throw new BizException(ErrorCodes.FORBIDDEN, "密码错误次数过多，账号已锁定，请稍后再试");
        }
        if (!encoder.matches(req.getPassword(), user.getPasswordHash())) {
            int fail = (user.getFailCount() == null ? 0 : user.getFailCount()) + 1;
            user.setFailCount(fail);
            if (fail >= Constants.LOGIN_MAX_FAIL) {
                user.setLockedUntil(Instant.now().plus(Constants.LOGIN_LOCK_MIN, ChronoUnit.MINUTES));
                user.setFailCount(0);
            }
            users.save(user);
            throw new BizException(ErrorCodes.BAD_REQUEST, "用户名或密码不正确");
        }
        if (adminOnly && !"ADMIN".equals(user.getRole())) {
            throw new BizException(ErrorCodes.FORBIDDEN, "该账号不是管理员");
        }
        user.setFailCount(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(Instant.now());
        users.save(user);
        return tokens(user);
    }

    public TokenResponse refresh(String refreshToken) {
        try {
            var claims = jwtService.parse(refreshToken);
            if (!"refresh".equals(claims.get(JwtService.CLAIM_TYPE, String.class))) {
                throw new BizException(ErrorCodes.UNAUTHORIZED, "refreshToken 无效");
            }
            Long userId = Long.valueOf(claims.getSubject());
            AppUser user = users.findById(userId)
                    .orElseThrow(() -> new BizException(ErrorCodes.UNAUTHORIZED, "用户不存在"));
            return tokens(user);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCodes.UNAUTHORIZED, "refreshToken 已失效，请重新登录");
        }
    }

    public MeVO me(Long userId) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> BizException.notFound("用户不存在"));
        MeVO vo = new MeVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setPhoneMasked(maskPhone(user.getPhone()));
        vo.setPrivacyScope(user.getPrivacyScope());
        vo.setEmergencyContactName(user.getEmergencyContactName());
        vo.setEmergencyContactPhone(user.getEmergencyContactPhone());
        return vo;
    }

    @Transactional
    public void updatePrivacy(Long userId, PrivacyUpdateRequest req) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> BizException.notFound("用户不存在"));
        if (req.getEmergencyContactName() != null) {
            user.setEmergencyContactName(req.getEmergencyContactName());
        }
        if (req.getEmergencyContactPhone() != null) {
            user.setEmergencyContactPhone(req.getEmergencyContactPhone());
        }
        if (req.getPrivacyScope() != null) {
            user.setPrivacyScope(req.getPrivacyScope());
        }
        users.save(user);
    }

    @Transactional
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> BizException.notFound("用户不存在"));
        if (!encoder.matches(oldPassword, user.getPasswordHash())) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "原密码不正确");
        }
        if (newPassword == null || newPassword.length() < Constants.PASSWORD_MIN_LEN) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "新密码至少 " + Constants.PASSWORD_MIN_LEN + " 位");
        }
        user.setPasswordHash(encoder.encode(newPassword));
        users.save(user);
    }

    public TokenResponse tokens(AppUser user) {
        return new TokenResponse(
                jwtService.issueAccess(user.getId(), user.getUsername(), user.getRole()),
                jwtService.issueRefresh(user.getId(), user.getUsername(), user.getRole()),
                user.getId(),
                user.getUsername(),
                user.getRole());
    }

    /** 138****8000；长度不足直接全遮。 */
    static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone == null ? null : "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}