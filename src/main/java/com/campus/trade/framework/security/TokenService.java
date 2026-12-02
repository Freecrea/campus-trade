package com.campus.trade.framework.security;

import com.campus.trade.common.constant.CacheConstants;
import com.campus.trade.common.exception.ServiceException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 令牌服务：UUID 令牌 + Redis 存储登录态
 * 相比纯 JWT 的好处是可以主动踢人、续期；代价是每次请求多一次 Redis 读
 */
@Service
public class TokenService {

    /** 剩余有效期不足 20 分钟时自动续期 */
    private static final long REFRESH_THRESHOLD_MILLIS = 20 * 60 * 1000L;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${token.expire-minutes:720}")
    private long expireMinutes;

    public TokenService(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public String createToken(LoginUser loginUser) {
        String token = UUID.randomUUID().toString().replace("-", "");
        loginUser.setToken(token);
        refreshToken(loginUser);
        return token;
    }

    public void refreshToken(LoginUser loginUser) {
        long now = System.currentTimeMillis();
        loginUser.setLoginTime(now);
        loginUser.setExpireTime(now + expireMinutes * 60 * 1000);
        try {
            redisTemplate.opsForValue().set(
                    CacheConstants.LOGIN_TOKEN + loginUser.getToken(),
                    objectMapper.writeValueAsString(loginUser),
                    expireMinutes,
                    TimeUnit.MINUTES);
        } catch (JsonProcessingException e) {
            throw new ServiceException("登录状态保存失败");
        }
    }

    public LoginUser getLoginUser(String token) {
        String json = redisTemplate.opsForValue().get(CacheConstants.LOGIN_TOKEN + token);
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(json, LoginUser.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    public boolean needRefresh(LoginUser loginUser) {
        return loginUser.getExpireTime() != null
                && loginUser.getExpireTime() - System.currentTimeMillis() < REFRESH_THRESHOLD_MILLIS;
    }

    public void delLoginUser(String token) {
        redisTemplate.delete(CacheConstants.LOGIN_TOKEN + token);
    }
}
