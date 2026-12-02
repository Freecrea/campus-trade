package com.campus.trade.framework.security;

import com.campus.trade.modules.system.domain.SysUser;

/**
 * 登录用户：存入 Redis（JSON），请求时还原到 SecurityContext
 * 不存放密码等敏感信息
 */
public class LoginUser {

    private Long userId;
    private String userName;
    private String nickName;
    private String role;
    private String token;
    private Long loginTime;
    private Long expireTime;

    public LoginUser() {
    }

    public LoginUser(SysUser user) {
        this.userId = user.getId();
        this.userName = user.getUserName();
        this.nickName = user.getNickName();
        this.role = user.getRole();
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getNickName() {
        return nickName;
    }

    public void setNickName(String nickName) {
        this.nickName = nickName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public Long getLoginTime() {
        return loginTime;
    }

    public void setLoginTime(Long loginTime) {
        this.loginTime = loginTime;
    }

    public Long getExpireTime() {
        return expireTime;
    }

    public void setExpireTime(Long expireTime) {
        this.expireTime = expireTime;
    }
}
