package com.hiking.afw.security;

import com.hiking.common.BizException;
import com.hiking.common.ErrorCodes;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 取当前登录用户。所有 Service 都从这里拿 userId，禁止从请求体里信任 userId。
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new BizException(ErrorCodes.UNAUTHORIZED, "未登录或登录已过期");
        }
        try {
            return Long.valueOf(auth.getName());
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCodes.UNAUTHORIZED, "登录信息异常，请重新登录");
        }
    }

    public static String role() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities().isEmpty()) {
            return "";
        }
        return auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
    }
}