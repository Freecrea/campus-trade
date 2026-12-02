package com.campus.trade.modules.order.controller;

import com.campus.trade.common.core.AjaxResult;
import com.campus.trade.modules.order.service.IOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模拟第三方支付回调入口：真实项目需要验签 + 金额校验，这里只演示幂等处理
 */
@Tag(name = "支付回调")
@RestController
@RequestMapping("/api/pay")
public class PayCallbackController {

    private final IOrderService orderService;

    public PayCallbackController(IOrderService orderService) {
        this.orderService = orderService;
    }

    @Operation(summary = "支付回调（重复回调会被幂等处理）")
    @PostMapping("/callback")
    public AjaxResult callback(@RequestParam String orderNo, @RequestParam String tradeNo) {
        orderService.payCallback(orderNo, tradeNo);
        return AjaxResult.success();
    }
}
