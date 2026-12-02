package com.campus.trade.common.utils;

import com.campus.trade.common.exception.ServiceException;
import com.campus.trade.framework.security.LoginUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 从 SecurityContext 中取当前登录用户，避免每个接口都解析 token
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static LoginUser getLoginUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LoginUser loginUser)) {
            throw new ServiceException(401, "未登录或登录已过期");
        }
        return loginUser;
    }

    public static Long getUserId() {
        return getLoginUser().getUserId();
    }

    public static String getUserName() {
        return getLoginUser().getUserName();
    }
}
