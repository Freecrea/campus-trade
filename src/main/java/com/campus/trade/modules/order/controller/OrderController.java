package com.campus.trade.modules.order.controller;

import com.campus.trade.common.core.AjaxResult;
import com.campus.trade.common.core.TableDataInfo;
import com.campus.trade.modules.order.dto.OrderCreateBody;
import com.campus.trade.modules.order.service.IOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "订单")
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final IOrderService orderService;

    public OrderController(IOrderService orderService) {
        this.orderService = orderService;
    }

    @Operation(summary = "下单（需携带 Idempotency-Key 请求头）")
    @PostMapping
    public AjaxResult create(@RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                             @RequestBody @Valid OrderCreateBody body) {
        return AjaxResult.success("下单成功", orderService.create(body, idempotencyKey));
    }

    @Operation(summary = "订单列表")
    @GetMapping
    public TableDataInfo list(@RequestParam(defaultValue = "1") int pageNum,
                              @RequestParam(defaultValue = "10") int pageSize,
                              @RequestParam(defaultValue = "buyer") String role,
                              @RequestParam(required = false) Integer status) {
        return orderService.selectMyOrders(pageNum, pageSize, role, status);
    }

    @Operation(summary = "订单详情")
    @GetMapping("/{orderNo}")
    public AjaxResult detail(@PathVariable String orderNo) {
        return AjaxResult.success(orderService.selectDetail(orderNo));
    }

    @Operation(summary = "模拟支付")
    @PostMapping("/{orderNo}/pay")
    public AjaxResult pay(@PathVariable String orderNo) {
        return AjaxResult.success("支付成功").put("tradeNo", orderService.pay(orderNo));
    }

    @Operation(summary = "取消订单")
    @PostMapping("/{orderNo}/cancel")
    public AjaxResult cancel(@PathVariable String orderNo) {
        orderService.cancel(orderNo);
        return AjaxResult.success("取消成功");
    }

    @Operation(summary = "卖家发货")
    @PostMapping("/{orderNo}/ship")
    public AjaxResult ship(@PathVariable String orderNo) {
        orderService.ship(orderNo);
        return AjaxResult.success("发货成功");
    }

    @Operation(summary = "买家确认收货")
    @PostMapping("/{orderNo}/confirm")
    public AjaxResult confirm(@PathVariable String orderNo) {
        orderService.confirm(orderNo);
        return AjaxResult.success("交易完成");
    }
}
