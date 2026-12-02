package com.campus.trade.modules.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.trade.common.constant.CacheConstants;
import com.campus.trade.common.core.TableDataInfo;
import com.campus.trade.common.exception.ServiceException;
import com.campus.trade.common.utils.OrderNoGenerator;
import com.campus.trade.common.utils.SecurityUtils;
import com.campus.trade.modules.order.domain.PaymentRecord;
import com.campus.trade.modules.order.domain.TradeOrder;
import com.campus.trade.modules.order.dto.OrderCreateBody;
import com.campus.trade.modules.order.mapper.PaymentRecordMapper;
import com.campus.trade.modules.order.mapper.TradeOrderMapper;
import com.campus.trade.modules.order.service.IOrderService;
import com.campus.trade.modules.product.domain.Product;
import com.campus.trade.modules.product.mapper.ProductMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
public class OrderServiceImpl implements IOrderService {

    /** 订单超时时间：30 分钟未支付自动关闭 */
    private static final long ORDER_TIMEOUT_MINUTES = 30;
    /** 幂等键保留时间 */
    private static final Duration IDEMPOTENT_TTL = Duration.ofMinutes(10);

    private final TradeOrderMapper orderMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final ProductMapper productMapper;
    private final StringRedisTemplate redisTemplate;

    public OrderServiceImpl(TradeOrderMapper orderMapper,
                            PaymentRecordMapper paymentRecordMapper,
                            ProductMapper productMapper,
                            StringRedisTemplate redisTemplate) {
        this.orderMapper = orderMapper;
        this.paymentRecordMapper = paymentRecordMapper;
        this.productMapper = productMapper;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 下单：幂等键 + 商品 CAS 锁单 + 订单落库，三步在同一事务内
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public TradeOrder create(OrderCreateBody body, String idempotencyKey) {
        if (!StringUtils.hasText(idempotencyKey)) {
            throw new ServiceException(400, "缺少 Idempotency-Key 请求头");
        }
        Long buyerId = SecurityUtils.getUserId();
        String idempotentKey = CacheConstants.ORDER_IDEMPOTENT + buyerId + ":" + idempotencyKey;
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(idempotentKey, "1", IDEMPOTENT_TTL);
        if (!Boolean.TRUE.equals(acquired)) {
            throw new ServiceException(409, "请勿重复提交");
        }

        try {
            Product product = productMapper.selectById(body.productId());
            if (product == null) {
                throw new ServiceException(404, "商品不存在");
            }
            if (product.getSellerId().equals(buyerId)) {
                throw new ServiceException(400, "不能购买自己发布的商品");
            }
            if (product.getStatus() == null || product.getStatus() != Product.STATUS_ON_SALE) {
                throw new ServiceException(409, "商品已被下单或已下架");
            }

            // 一物一卖：条件更新保证并发下只有一个人能锁单成功
            int rows = productMapper.lockForSale(product.getId());
            if (rows == 0) {
                throw new ServiceException(409, "手慢了，商品已被别人下单");
            }

            TradeOrder order = new TradeOrder();
            order.setOrderNo(OrderNoGenerator.next());
            order.setBuyerId(buyerId);
            order.setSellerId(product.getSellerId());
            order.setProductId(product.getId());
            order.setAmount(product.getPrice());
            order.setStatus(TradeOrder.STATUS_WAIT_PAY);
            order.setVersion(0);
            orderMapper.insert(order);

            evictProductCache(product.getId());
            return order;
        } catch (RuntimeException e) {
            // 业务失败释放幂等键，允许用户重试
            redisTemplate.delete(idempotentKey);
            throw e;
        }
    }

    /**
     * 模拟支付：真实项目这里会调用第三方下单接口，这里直接触发一次回调
     */
    @Override
    public String pay(String orderNo) {
        TradeOrder order = getByOrderNo(orderNo);
        if (!order.getBuyerId().equals(SecurityUtils.getUserId())) {
            throw new ServiceException(403, "只有买家可以支付该订单");
        }
        if (order.getStatus() != TradeOrder.STATUS_WAIT_PAY) {
            throw new ServiceException(409, "当前订单状态不允许支付");
        }
        String tradeNo = "MOCK" + System.currentTimeMillis() + ThreadLocalRandom.current().nextInt(100, 1000);
        payCallback(orderNo, tradeNo);
        return tradeNo;
    }

    /**
     * 支付回调：前置状态校验 + trade_no 唯一索引 + 订单状态 CAS，三重保证重复回调不产生脏数据
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void payCallback(String orderNo, String tradeNo) {
        TradeOrder order = getByOrderNo(orderNo);
        // 非待支付订单直接忽略：防止已支付订单收到新回调时写入多余支付记录
        if (order.getStatus() != TradeOrder.STATUS_WAIT_PAY) {
            log.info("订单非待支付状态，忽略回调 orderNo={} status={}", orderNo, order.getStatus());
            return;
        }

        Long exists = paymentRecordMapper.selectCount(
                new LambdaQueryWrapper<PaymentRecord>().eq(PaymentRecord::getTradeNo, tradeNo));
        if (exists != null && exists > 0) {
            log.info("重复回调，直接忽略 tradeNo={}", tradeNo);
            return;
        }

        PaymentRecord record = new PaymentRecord();
        record.setTradeNo(tradeNo);
        record.setOrderNo(orderNo);
        record.setChannel("MOCK");
        record.setAmount(order.getAmount());
        record.setStatus(1);
        record.setCallbackTime(LocalDateTime.now());
        try {
            paymentRecordMapper.insert(record);
        } catch (DuplicateKeyException e) {
            // 并发回调撞唯一索引，同样视为已处理
            log.info("并发重复回调，已忽略 tradeNo={}", tradeNo);
            return;
        }

        int rows = orderMapper.markPaid(orderNo);
        if (rows == 0) {
            log.warn("订单状态已变更，忽略本次回调 orderNo={}", orderNo);
            return;
        }
        // 支付成功：商品从「锁定」推进到「已售出」，CAS 保证不重复推进
        productMapper.markSold(order.getProductId());
        evictProductCache(order.getProductId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(String orderNo) {
        TradeOrder order = getByOrderNo(orderNo);
        if (!order.getBuyerId().equals(SecurityUtils.getUserId())) {
            throw new ServiceException(403, "只有买家可以取消该订单");
        }
        if (order.getStatus() != TradeOrder.STATUS_WAIT_PAY) {
            throw new ServiceException(409, "只有待支付订单可以取消");
        }
        int rows = orderMapper.updateStatus(orderNo, TradeOrder.STATUS_WAIT_PAY, TradeOrder.STATUS_CANCELED);
        if (rows == 0) {
            throw new ServiceException(409, "订单状态已变更，请刷新后重试");
        }
        productMapper.releaseLock(order.getProductId());
        evictProductCache(order.getProductId());
    }

    @Override
    public void ship(String orderNo) {
        TradeOrder order = getByOrderNo(orderNo);
        if (!order.getSellerId().equals(SecurityUtils.getUserId())) {
            throw new ServiceException(403, "只有卖家可以发货");
        }
        if (order.getStatus() != TradeOrder.STATUS_PAID) {
            throw new ServiceException(409, "只有已支付订单可以发货");
        }
        int rows = orderMapper.updateStatus(orderNo, TradeOrder.STATUS_PAID, TradeOrder.STATUS_SHIPPED);
        if (rows == 0) {
            throw new ServiceException(409, "订单状态已变更，请刷新后重试");
        }
    }

    @Override
    public void confirm(String orderNo) {
        TradeOrder order = getByOrderNo(orderNo);
        if (!order.getBuyerId().equals(SecurityUtils.getUserId())) {
            throw new ServiceException(403, "只有买家可以确认收货");
        }
        if (order.getStatus() != TradeOrder.STATUS_SHIPPED) {
            throw new ServiceException(409, "只有已发货订单可以确认收货");
        }
        int rows = orderMapper.updateStatus(orderNo, TradeOrder.STATUS_SHIPPED, TradeOrder.STATUS_FINISHED);
        if (rows == 0) {
            throw new ServiceException(409, "订单状态已变更，请刷新后重试");
        }
    }

    @Override
    public TradeOrder selectDetail(String orderNo) {
        TradeOrder order = getByOrderNo(orderNo);
        Long userId = SecurityUtils.getUserId();
        if (!order.getBuyerId().equals(userId) && !order.getSellerId().equals(userId)) {
            throw new ServiceException(403, "无权查看该订单");
        }
        return order;
    }

    @Override
    public TableDataInfo selectMyOrders(int pageNum, int pageSize, String role, Integer status) {
        Long userId = SecurityUtils.getUserId();
        LambdaQueryWrapper<TradeOrder> wrapper = new LambdaQueryWrapper<>();
        if ("seller".equalsIgnoreCase(role)) {
            wrapper.eq(TradeOrder::getSellerId, userId);
        } else {
            wrapper.eq(TradeOrder::getBuyerId, userId);
        }
        wrapper.eq(status != null, TradeOrder::getStatus, status)
                .orderByDesc(TradeOrder::getCreateTime);

        Page<TradeOrder> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        return TableDataInfo.build(orderMapper.selectPage(page, wrapper));
    }

    /**
     * 关闭超时未支付订单：生产环境改用 RabbitMQ 延迟消息，这里用定时任务便于本地运行
     */
    @Override
    public void closeExpiredOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(ORDER_TIMEOUT_MINUTES);
        List<TradeOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getStatus, TradeOrder.STATUS_WAIT_PAY)
                .lt(TradeOrder::getCreateTime, deadline)
                .last("LIMIT 100"));

        for (TradeOrder order : orders) {
            try {
                int rows = orderMapper.updateStatus(order.getOrderNo(),
                        TradeOrder.STATUS_WAIT_PAY, TradeOrder.STATUS_CANCELED);
                if (rows > 0) {
                    productMapper.releaseLock(order.getProductId());
                    evictProductCache(order.getProductId());
                    log.info("超时订单已关闭 orderNo={}", order.getOrderNo());
                }
            } catch (Exception e) {
                log.error("关闭超时订单失败 orderNo={}", order.getOrderNo(), e);
            }
        }
    }

    private TradeOrder getByOrderNo(String orderNo) {
        TradeOrder order = orderMapper.selectOne(
                new LambdaQueryWrapper<TradeOrder>().eq(TradeOrder::getOrderNo, orderNo));
        if (order == null) {
            throw new ServiceException(404, "订单不存在");
        }
        return order;
    }

    private void evictProductCache(Long productId) {
        redisTemplate.delete(CacheConstants.PRODUCT_DETAIL + productId);
    }
}
