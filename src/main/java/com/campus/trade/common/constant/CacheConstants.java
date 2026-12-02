package com.campus.trade.common.constant;

/**
 * Redis key 统一在这里定义，避免各处手写字符串拼错
 */
public final class CacheConstants {

    /** 商品详情缓存 */
    public static final String PRODUCT_DETAIL = "product:detail:";
    /** 商品详情重建锁 */
    public static final String PRODUCT_LOCK = "product:lock:";
    /** 空值缓存标记，用于防穿透 */
    public static final String NULL_VALUE = "__NULL__";
    /** 下单幂等键 */
    public static final String ORDER_IDEMPOTENT = "order:idem:";
    /** 登录令牌 */
    public static final String LOGIN_TOKEN = "login:token:";

    private CacheConstants() {
    }
}
