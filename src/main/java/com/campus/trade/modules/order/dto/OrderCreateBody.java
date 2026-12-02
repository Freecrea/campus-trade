package com.campus.trade.modules.order.dto;

import jakarta.validation.constraints.NotNull;

public record OrderCreateBody(@NotNull(message = "商品 ID 不能为空") Long productId) {
}
