package com.campus.trade.modules.product.service;

import com.campus.trade.common.core.TableDataInfo;
import com.campus.trade.modules.product.domain.Product;
import com.campus.trade.modules.product.dto.ProductSaveBody;

public interface IProductService {

    TableDataInfo selectPage(int pageNum, int pageSize, Long categoryId, String keyword, String sort);

    Product selectDetail(Long id);

    Long publish(ProductSaveBody body);

    void update(Long id, ProductSaveBody body);

    void offShelf(Long id);
}
