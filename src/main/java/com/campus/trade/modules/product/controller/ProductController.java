package com.campus.trade.modules.product.controller;

import com.campus.trade.common.core.AjaxResult;
import com.campus.trade.common.core.TableDataInfo;
import com.campus.trade.common.exception.ServiceException;
import com.campus.trade.modules.product.domain.Product;
import com.campus.trade.modules.product.dto.ProductSaveBody;
import com.campus.trade.modules.product.service.IProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "商品")
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final IProductService productService;

    public ProductController(IProductService productService) {
        this.productService = productService;
    }

    @Operation(summary = "商品列表：分页 + 分类 + 关键词 + 排序")
    @GetMapping
    public TableDataInfo list(@RequestParam(defaultValue = "1") int pageNum,
                              @RequestParam(defaultValue = "10") int pageSize,
                              @RequestParam(required = false) Long categoryId,
                              @RequestParam(required = false) String keyword,
                              @RequestParam(defaultValue = "new") String sort) {
        return productService.selectPage(pageNum, pageSize, categoryId, keyword, sort);
    }

    @Operation(summary = "商品详情（走 Redis 缓存）")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable Long id) {
        Product product = productService.selectDetail(id);
        if (product == null) {
            throw new ServiceException(404, "商品不存在");
        }
        return AjaxResult.success(product);
    }

    @Operation(summary = "发布商品")
    @PostMapping
    public AjaxResult publish(@RequestBody @Valid ProductSaveBody body) {
        return AjaxResult.success("发布成功").put("productId", productService.publish(body));
    }

    @Operation(summary = "修改商品")
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable Long id, @RequestBody @Valid ProductSaveBody body) {
        productService.update(id, body);
        return AjaxResult.success("修改成功");
    }

    @Operation(summary = "下架商品")
    @DeleteMapping("/{id}")
    public AjaxResult offShelf(@PathVariable Long id) {
        productService.offShelf(id);
        return AjaxResult.success("下架成功");
    }
}
