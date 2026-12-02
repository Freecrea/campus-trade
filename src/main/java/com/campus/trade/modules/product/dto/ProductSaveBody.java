package com.campus.trade.modules.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductSaveBody(
        @NotBlank(message = "标题不能为空")
        @Size(max = 80, message = "标题最多 80 个字符")
        String title,

        @NotBlank(message = "描述不能为空")
        String description,

        @NotNull(message = "价格不能为空")
        @DecimalMin(value = "0.01", message = "价格必须大于 0")
        BigDecimal price,

        @NotNull(message = "分类不能为空")
        Long categoryId,

        @NotNull(message = "成色不能为空")
        @Min(value = 1, message = "成色取值为 1-3")
        @Max(value = 3, message = "成色取值为 1-3")
        Integer conditionLevel,

        String coverUrl) {
}
