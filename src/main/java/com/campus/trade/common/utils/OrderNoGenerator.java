package com.campus.trade.common.utils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 订单号生成：时间 + 自增序列 + 随机数，共 20 位
 * 仅用于课程/实习项目演示，生产建议用雪花算法或号段服务
 */
public final class OrderNoGenerator {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final AtomicInteger SEQ = new AtomicInteger(0);

    private OrderNoGenerator() {
    }

    public static String next() {
        int seq = SEQ.updateAndGet(v -> (v + 1) % 10000);
        int random = ThreadLocalRandom.current().nextInt(10, 100);
        return LocalDateTime.now().format(FORMATTER) + String.format("%04d", seq) + random;
    }
}
