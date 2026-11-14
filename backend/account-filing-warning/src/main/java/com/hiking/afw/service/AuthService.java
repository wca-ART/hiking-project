package com.hiking.afw.service;

import com.hiking.afw.dto.CreateAdminRequest;
import com.hiking.afw.dto.LoginRequest;
import com.hiking.afw.dto.PrivacyUpdateRequest;
import com.hiking.afw.dto.RegisterRequest;
import com.hiking.afw.dto.TokenResponse;
import com.hiking.afw.entity.AppUser;
import com.hiking.afw.entity.EmergencyContact;
import com.hiking.afw.repository.AppUserRepository;
import com.hiking.afw.repository.EmergencyContactRepository;
import com.hiking.afw.security.JwtService;
import com.hiking.afw.vo.AppUserDetailVO;
import com.hiking.afw.vo.AppUserVO;
import com.hiking.afw.vo.ContactVO;
import com.hiking.afw.vo.MeVO;
import com.hiking.common.BizException;
import com.hiking.common.Constants;
import com.hiking.common.ErrorCodes;
import com.hiking.common.PageResult;
import com.hiking.common.audit.Auditable;
import com.hiking.common.crypto.AesGcmCipher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * 注册 / 登录 / 刷新 token / 个人信息 / 管理员账号维护。
 * 登录失败 5 次锁定 15 分钟（params.md）。
 *
 * 注意：login() 故意不加 @Transactional —— 失败计数必须立即落库，
 * 早期版本加了事务，save 之后抛异常会把计数一起回滚，锁定形同虚设。
 */
@Service
public class AuthService {

    private final AppUserRepository users;
    private final EmergencyContactRepository contacts;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;
    private final AesGcmCipher cipher;

    public AuthService(AppUserRepository users,
                       EmergencyContactRepository contacts,
                       PasswordEncoder encoder,
                       JwtService jwtService,
                       AesGcmCipher cipher) {
        this.users = users;
        this.contacts = contacts;
        this.encoder = encoder;
        this.jwtService = jwtService;
        this.cipher = cipher;
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        String idCard = req.getIdCard() == null ? "" : req.getIdCard().replaceAll("\\s+", "").toUpperCase();
        if (idCard.isEmpty()) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "身份证号必填");
        }
        if (idCard.length() != 18 && idCard.length() != 15) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "身份证号格式不正确");
        }
        // 未填账号时由系统自动分配（u + 6 位数字），注册成功后可在"我的"查看
        String username = req.getUsername() == null ? "" : req.getUsername().trim();
        if (username.isEmpty()) {
            username = generateUsername();
        } else if (users.existsByUsername(username)) {
            throw BizException.conflict("用户名已被占用");
        }
        if (req.getPassword() == null || req.getPassword().length() < Constants.PASSWORD_MIN_LEN) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "密码至少 " + Constants.PASSWORD_MIN_LEN + " 位");
        }
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(encoder.encode(req.getPassword()));
        user.setRole("USER");
        user.setRealName(req.getRealName());
        user.setNickname(req.getNickname());
        user.setIdCardEnc(cipher.encrypt(idCard));
        user.setPhone(req.getPhone());
        user.setEmergencyContactName(req.getEmergencyContactName());
        user.setEmergencyContactPhone(req.getEmergencyContactPhone());
        user.setPrivacyScope("ADMIN");
        user.setSuperAdmin(Boolean.FALSE);
        user.setEnabled(Boolean.TRUE);
        user = users.save(user);

        // 兼容旧字段：注册时的紧急联系人同时落一条明细
        saveContact(user.getId(), req.getEmergencyContactName(), req.getEmergencyContactPhone(), null);
        return tokens(user);
    }

    /** 自动分配账号 ID：u + 6 位随机数字，重复则重试。 */
    private String generateUsername() {
        for (int i = 0; i < 30; i++) {
            String candidate = "u" + (100000 + (int) (Math.random() * 900000));
            if (!users.existsByUsername(candidate)) {
                return candidate;
            }
        }
        throw new BizException(ErrorCodes.INTERNAL, "账号分配失败，请重试");
    }

    /** 不加事务：失败计数、锁定时间要能落库。 */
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
        vo.setNickname(user.getNickname());
        vo.setRole(user.getRole());
        vo.setSuperAdmin(Boolean.TRUE.equals(user.getSuperAdmin()));
        vo.setPhoneMasked(maskPhone(user.getPhone()));
        vo.setIdCardMasked(maskIdCard(decryptIdCard(user)));
        vo.setPrivacyScope(user.getPrivacyScope());
        vo.setEmergencyContactName(user.getEmergencyContactName());
        vo.setEmergencyContactPhone(user.getEmergencyContactPhone());
        List<ContactVO> list = new ArrayList<>();
        for (EmergencyContact c : contacts.findByUserIdOrderByIdAsc(userId)) {
            list.add(ContactVO.of(c));
        }
        vo.setContacts(list);
        return vo;
    }

    @Transactional
    public void updatePrivacy(Long userId, PrivacyUpdateRequest req) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> BizException.notFound("用户不存在"));
        if (req.getNickname() != null) {
            user.setNickname(req.getNickname());
        }
        if (req.getRealName() != null && !req.getRealName().isBlank()) {
            user.setRealName(req.getRealName());
        }
        if (req.getPrivacyScope() != null) {
            user.setPrivacyScope(req.getPrivacyScope());
        }
        if (req.getContacts() != null) {
            contacts.deleteByUserId(userId);
            for (PrivacyUpdateRequest.Contact c : req.getContacts()) {
                if (c == null || c.getName() == null || c.getName().isBlank() || c.getPhone() == null) {
                    continue;
                }
                saveContact(userId, c.getName(), c.getPhone(), c.getRelation());
            }
            syncLegacyContact(user, req.getContacts());
        } else {
            if (req.getEmergencyContactName() != null) {
                user.setEmergencyContactName(req.getEmergencyContactName());
            }
            if (req.getEmergencyContactPhone() != null) {
                user.setEmergencyContactPhone(req.getEmergencyContactPhone());
            }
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

    // ===================== App「我的设置」 =====================

    @Transactional
    public void changeUsername(Long userId, String username) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> BizException.notFound("用户不存在"));
        String name = username == null ? "" : username.trim();
        if (name.length() < Constants.USERNAME_MIN_LEN || name.length() > Constants.USERNAME_MAX_LEN) {
            throw new BizException(ErrorCodes.BAD_REQUEST,
                    "用户名长度需为 " + Constants.USERNAME_MIN_LEN + "–" + Constants.USERNAME_MAX_LEN + " 位");
        }
        if (name.equals(user.getUsername())) {
            return;
        }
        if (users.existsByUsername(name)) {
            throw BizException.conflict("用户名已被占用");
        }
        user.setUsername(name);
        users.save(user);
    }

    @Transactional
    public void changePhone(Long userId, String phone) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> BizException.notFound("用户不存在"));
        if (phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "手机号格式不正确");
        }
        user.setPhone(phone);
        users.save(user);
    }

    /** 实名信息：姓名必填；身份证号传了才覆盖（服务端加密后存 id_card_enc）。 */
    @Transactional
    public void updateRealName(Long userId, String realName, String idCard) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> BizException.notFound("用户不存在"));
        String name = realName == null ? "" : realName.trim();
        if (name.length() < 2) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "请输入真实姓名");
        }
        user.setRealName(name);
        if (idCard != null && !idCard.isBlank()) {
            String card = idCard.trim().toUpperCase();
            if (!(card.matches("^\\d{17}[\\dX]$") || card.matches("^\\d{15}$"))) {
                throw new BizException(ErrorCodes.BAD_REQUEST, "身份证号格式不正确");
            }
            user.setIdCardEnc(cipher.encrypt(card));
        }
        users.save(user);
    }

    /** 账号注销：停用账号，登录直接拒绝；已产生的备案保留，供管理端追溯。 */
    @Transactional
    @Auditable(action = "ACCOUNT_CANCEL", targetType = "APP_USER")
    public void cancelAccount(Long userId) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> BizException.notFound("用户不存在"));
        if ("ADMIN".equals(user.getRole())) {
            throw BizException.forbidden("管理员账号不能自助注销");
        }
        user.setEnabled(Boolean.FALSE);
        users.save(user);
    }

    // ===================== 管理端：用户人员管理 =====================

    public PageResult<AppUserVO> searchAppUsers(String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<AppUser> result = (keyword == null || keyword.isBlank())
                ? users.findByRole("USER", pageable)
                : users.searchUsers("%" + keyword.trim().toLowerCase() + "%", pageable);
        List<AppUserVO> list = new ArrayList<>();
        for (AppUser u : result.getContent()) {
            list.add(toAppUserVO(u));
        }
        return PageResult.of(result.getTotalElements(), page, size, list);
    }

    /**
     * 用户详情。sensitive=true（仅超管）时返回完整手机号 / 身份证号 / 紧急联系人电话；
     * 否则一律只给掩码，防止副管理员越权查看公民个人信息。
     */
    public AppUserDetailVO appUser(Long userId, boolean sensitive) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> BizException.notFound("用户不存在"));
        AppUserDetailVO vo = new AppUserDetailVO();
        copyAppUser(user, vo);
        if (sensitive) {
            vo.setPhone(user.getPhone());
            vo.setIdCard(decryptIdCard(user));
            vo.setEmergencyContactPhone(user.getEmergencyContactPhone());
        }
        return vo;
    }

    /** 当前账号是否为超管（ADMIN 且 super_admin=true）。 */
    public boolean isSuperAdmin(Long userId) {
        return users.findById(userId)
                .map(u -> "ADMIN".equals(u.getRole()) && Boolean.TRUE.equals(u.getSuperAdmin()))
                .orElse(false);
    }

    private AppUserVO toAppUserVO(AppUser user) {
        AppUserVO vo = new AppUserVO();
        copyAppUser(user, vo);
        return vo;
    }

    private void copyAppUser(AppUser user, AppUserVO vo) {
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRealName(user.getRealName());
        vo.setPhoneMasked(maskPhone(user.getPhone()));
        vo.setIdCardMasked(maskIdCard(decryptIdCard(user)));
        vo.setRole(user.getRole());
        vo.setPrivacyScope(user.getPrivacyScope());
        vo.setEnabled(user.getEnabled());
        vo.setEmergencyContactName(user.getEmergencyContactName());
        vo.setEmergencyContactPhone(maskPhone(user.getEmergencyContactPhone()));
        vo.setCreatedAt(user.getCreatedAt());
        vo.setLastLoginAt(user.getLastLoginAt());
    }

    private String decryptIdCard(AppUser user) {
        String enc = user.getIdCardEnc();
        if (enc == null || enc.isBlank()) {
            return null;
        }
        try {
            return cipher.decrypt(enc);
        } catch (Exception e) {
            return null;
        }
    }

    /** 330***********1234：保留前 3 后 4。 */
    static String maskIdCard(String idCard) {
        if (idCard == null || idCard.isBlank()) {
            return null;
        }
        if (idCard.length() < 8) {
            return "***";
        }
        return idCard.substring(0, 3) + "***********" + idCard.substring(idCard.length() - 4);
    }

    // ===================== 管理员账号（R3） =====================

    @Transactional
    @Auditable(action = "ADMIN_CREATE", targetType = "APP_USER")
    public MeVO createAdmin(Long actorId, CreateAdminRequest req) {
        AppUser actor = users.findById(actorId)
                .orElseThrow(() -> BizException.notFound("用户不存在"));
        if (!"ADMIN".equals(actor.getRole()) || !Boolean.TRUE.equals(actor.getSuperAdmin())) {
            throw BizException.forbidden("只有初始管理员可以添加其他管理员");
        }
        if (users.existsByUsername(req.getUsername())) {
            throw BizException.conflict("用户名已被占用");
        }
        AppUser admin = new AppUser();
        admin.setUsername(req.getUsername());
        admin.setPasswordHash(encoder.encode(req.getPassword()));
        admin.setRole("ADMIN");
        admin.setRealName(req.getRealName());
        admin.setPhone(req.getPhone());
        admin.setPrivacyScope("ADMIN");
        admin.setSuperAdmin(Boolean.FALSE);
        admin.setEnabled(Boolean.TRUE);
        admin = users.save(admin);
        MeVO vo = new MeVO();
        vo.setUserId(admin.getId());
        vo.setUsername(admin.getUsername());
        vo.setRealName(admin.getRealName());
        vo.setRole(admin.getRole());
        vo.setSuperAdmin(false);
        return vo;
    }

    /**
     * 撤除副管理员（仅超管）。优先物理删除；若该账号已被预警/反馈等历史记录引用
     * （外键约束），降级为停用，保证历史追溯不断链。
     *
     * @return "DELETED" 已彻底删除；"DISABLED" 因存在历史引用改为停用
     */
    @Transactional
    @Auditable(action = "ADMIN_DELETE", targetType = "APP_USER")
    public String deleteAdmin(Long actorId, Long targetId) {
        requireSuperAdmin(actorId);
        AppUser target = users.findById(targetId)
                .orElseThrow(() -> BizException.notFound("管理员不存在"));
        if (!"ADMIN".equals(target.getRole())) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "只能撤除管理员账号");
        }
        if (Boolean.TRUE.equals(target.getSuperAdmin())) {
            throw BizException.forbidden("不能撤除初始管理员");
        }
        if (actorId.equals(targetId)) {
            throw BizException.forbidden("不能撤除自己");
        }
        try {
            users.delete(target);
            users.flush();
            return "DELETED";
        } catch (DataIntegrityViolationException e) {
            target.setEnabled(Boolean.FALSE);
            users.save(target);
            return "DISABLED";
        }
    }

    /** 校验调用者是超管，否则 403。 */
    private void requireSuperAdmin(Long actorId) {
        AppUser actor = users.findById(actorId)
                .orElseThrow(() -> BizException.notFound("用户不存在"));
        if (!"ADMIN".equals(actor.getRole()) || !Boolean.TRUE.equals(actor.getSuperAdmin())) {
            throw BizException.forbidden("只有初始管理员可以操作管理员账号");
        }
    }

    /** 管理员列表（含副管理员资料）：仅超管可看，副管理员不可见。 */
    public List<MeVO> listAdmins(Long actorId) {
        requireSuperAdmin(actorId);
        return users.findAll().stream()
                .filter(u -> "ADMIN".equals(u.getRole()))
                .map(u -> {
                    MeVO vo = new MeVO();
                    vo.setUserId(u.getId());
                    vo.setUsername(u.getUsername());
                    vo.setRealName(u.getRealName());
                    vo.setNickname(u.getNickname());
                    vo.setRole(u.getRole());
                    vo.setSuperAdmin(Boolean.TRUE.equals(u.getSuperAdmin()));
                    vo.setPhoneMasked(maskPhone(u.getPhone()));
                    // 仅超管能走到这里（上方 requireSuperAdmin）：给出完整资料
                    vo.setPhone(u.getPhone());
                    vo.setIdCard(decryptIdCard(u));
                    vo.setEmergencyContactPhoneFull(u.getEmergencyContactPhone());
                    return vo;
                })
                .toList();
    }

    public TokenResponse tokens(AppUser user) {
        return new TokenResponse(
                jwtService.issueAccess(user.getId(), user.getUsername(), user.getRole()),
                jwtService.issueRefresh(user.getId(), user.getUsername(), user.getRole()),
                user.getId(),
                user.getUsername(),
                user.getRole());
    }

    // ===================== 内部 =====================

    private void saveContact(Long userId, String name, String phone, String relation) {
        if (name == null || name.isBlank() || phone == null || phone.isBlank()) {
            return;
        }
        EmergencyContact c = new EmergencyContact();
        c.setUserId(userId);
        c.setName(name);
        c.setPhone(phone);
        c.setRelation(relation);
        contacts.save(c);
    }

    private void syncLegacyContact(AppUser user, List<PrivacyUpdateRequest.Contact> list) {
        PrivacyUpdateRequest.Contact first = list.stream()
                .filter(c -> c != null && c.getName() != null && c.getPhone() != null)
                .findFirst()
                .orElse(null);
        user.setEmergencyContactName(first == null ? null : first.getName());
        user.setEmergencyContactPhone(first == null ? null : first.getPhone());
    }

    /** 138****8000；长度不足直接全遮。 */
    static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone == null ? null : "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}