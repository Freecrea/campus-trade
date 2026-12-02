package com.campus.trade.modules.order.service;

import com.campus.trade.common.core.TableDataInfo;
import com.campus.trade.modules.order.domain.TradeOrder;
import com.campus.trade.modules.order.dto.OrderCreateBody;

public interface IOrderService {

    TradeOrder create(OrderCreateBody body, String idempotencyKey);

    String pay(String orderNo);

    void payCallback(String orderNo, String tradeNo);

    void cancel(String orderNo);

    void ship(String orderNo);

    void confirm(String orderNo);

    TradeOrder selectDetail(String orderNo);

    TableDataInfo selectMyOrders(int pageNum, int pageSize, String role, Integer status);

    void closeExpiredOrders();
}
