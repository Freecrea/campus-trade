package com.campus.trade.modules.order.task;

import com.campus.trade.modules.order.service.IOrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 超时未支付订单关闭任务
 * 面试说明：定时任务实现简单，但轮询有延迟；生产可用 RabbitMQ 延迟消息替代
 */
@Slf4j
@Component
public class OrderCloseTask {

    private final IOrderService orderService;

    public OrderCloseTask(IOrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(fixedDelay = 60_000L, initialDelay = 30_000L)
    public void closeExpiredOrders() {
        try {
            orderService.closeExpiredOrders();
        } catch (Exception e) {
            log.error("定时关闭超时订单异常", e);
        }
    }
}
