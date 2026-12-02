package com.campus.trade.modules.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.trade.common.constant.CacheConstants;
import com.campus.trade.common.core.TableDataInfo;
import com.campus.trade.common.exception.ServiceException;
import com.campus.trade.common.utils.SecurityUtils;
import com.campus.trade.modules.product.domain.Product;
import com.campus.trade.modules.product.dto.ProductSaveBody;
import com.campus.trade.modules.product.mapper.ProductMapper;
import com.campus.trade.modules.product.service.IProductService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class ProductServiceImpl implements IProductService {

    /** 商品详情缓存基础过期时间：30 分钟 */
    private static final long CACHE_TTL_SECONDS = 30 * 60L;
    /** 空值缓存过期时间：60 秒，防止缓存穿透 */
    private static final long NULL_TTL_SECONDS = 60L;
    /** 重建缓存互斥锁过期时间：10 秒，防止死锁 */
    private static final long LOCK_SECONDS = 10L;

    private final ProductMapper productMapper;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public ProductServiceImpl(ProductMapper productMapper, StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.productMapper = productMapper;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public TableDataInfo selectPage(int pageNum, int pageSize, Long categoryId, String keyword, String sort) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, Product.STATUS_ON_SALE)
                .eq(categoryId != null, Product::getCategoryId, categoryId)
                .like(StringUtils.hasText(keyword), Product::getTitle, keyword);

        String sortType = sort == null ? "new" : sort;
        switch (sortType) {
            case "price_asc" -> wrapper.orderByAsc(Product::getPrice);
            case "price_desc" -> wrapper.orderByDesc(Product::getPrice);
            default -> wrapper.orderByDesc(Product::getCreateTime).orderByDesc(Product::getId);
        }

        Page<Product> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        return TableDataInfo.build(productMapper.selectPage(page, wrapper));
    }

    /**
     * 商品详情：Cache-Aside + 空值缓存 + 互斥重建 + 随机 TTL
     */
    @Override
    public Product selectDetail(Long id) {
        String cacheKey = CacheConstants.PRODUCT_DETAIL + id;
        String cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            if (CacheConstants.NULL_VALUE.equals(cached)) {
                return null;
            }
            Product product = tryDeserialize(cached);
            if (product != null) {
                return product;
            }
            redisTemplate.delete(cacheKey);
        }

        String lockKey = CacheConstants.PRODUCT_LOCK + id;
        boolean locked = Boolean.TRUE.equals(
                redisTemplate.opsForValue().setIfAbsent(lockKey, "1", LOCK_SECONDS, TimeUnit.SECONDS));
        try {
            if (!locked) {
                // 没抢到锁：短暂等待后重试读缓存，避免大量请求同时回源
                sleepQuietly(50);
                cached = redisTemplate.opsForValue().get(cacheKey);
                if (cached != null) {
                    return CacheConstants.NULL_VALUE.equals(cached) ? null : tryDeserialize(cached);
                }
            }
            Product product = productMapper.selectById(id);
            if (product == null) {
                redisTemplate.opsForValue().set(cacheKey, CacheConstants.NULL_VALUE, NULL_TTL_SECONDS, TimeUnit.SECONDS);
                return null;
            }
            // 随机 TTL，避免同一时间大量 key 同时失效（雪崩）
            long ttl = CACHE_TTL_SECONDS + ThreadLocalRandom.current().nextLong(0, 300);
            redisTemplate.opsForValue().set(cacheKey, serialize(product), ttl, TimeUnit.SECONDS);
            return product;
        } finally {
            if (locked) {
                redisTemplate.delete(lockKey);
            }
        }
    }

    @Override
    public Long publish(ProductSaveBody body) {
        Product product = new Product();
        product.setSellerId(SecurityUtils.getUserId());
        fill(product, body);
        product.setStatus(Product.STATUS_ON_SALE);
        product.setViewCount(0);
        product.setFavoriteCount(0);
        product.setVersion(0);
        productMapper.insert(product);
        return product.getId();
    }

    @Override
    public void update(Long id, ProductSaveBody body) {
        Product product = productMapper.selectById(id);
        checkOwnerAndOnSale(product);
        fill(product, body);
        productMapper.updateById(product);
        evictCache(id);
    }

    @Override
    public void offShelf(Long id) {
        Product product = productMapper.selectById(id);
        checkOwnerAndOnSale(product);
        int rows = productMapper.updateStatus(id, Product.STATUS_ON_SALE, Product.STATUS_OFF_SHELF);
        if (rows == 0) {
            throw new ServiceException(409, "商品状态已变更，请刷新后重试");
        }
        evictCache(id);
    }

    private void checkOwnerAndOnSale(Product product) {
        if (product == null) {
            throw new ServiceException(404, "商品不存在");
        }
        if (!product.getSellerId().equals(SecurityUtils.getUserId())) {
            throw new ServiceException(403, "只能操作自己发布的商品");
        }
        if (product.getStatus() == null || product.getStatus() != Product.STATUS_ON_SALE) {
            throw new ServiceException(409, "只有在售商品可以操作");
        }
    }

    private void fill(Product product, ProductSaveBody body) {
        product.setTitle(body.title());
        product.setDescription(body.description());
        product.setPrice(body.price());
        product.setCategoryId(body.categoryId());
        product.setConditionLevel(body.conditionLevel());
        product.setCoverUrl(body.coverUrl());
    }

    private void evictCache(Long id) {
        redisTemplate.delete(CacheConstants.PRODUCT_DETAIL + id);
    }

    private String serialize(Product product) {
        try {
            return objectMapper.writeValueAsString(product);
        } catch (JsonProcessingException e) {
            throw new ServiceException("商品缓存写入失败");
        }
    }

    private Product tryDeserialize(String json) {
        try {
            return objectMapper.readValue(json, Product.class);
        } catch (JsonProcessingException e) {
            log.warn("商品缓存反序列化失败，已丢弃并回源数据库", e);
            return null;
        }
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
