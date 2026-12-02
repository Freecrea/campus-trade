package com.campus.trade.modules.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.trade.modules.product.domain.Product;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface ProductMapper extends BaseMapper<Product> {

    /**
     * 锁单：一物一卖，用条件更新（CAS）保证并发下只有一个人能买到
     * 返回 0 表示商品已不在售
     */
    @Update("UPDATE product SET status = 2, version = version + 1 WHERE id = #{id} AND status = 1")
    int lockForSale(@Param("id") Long id);

    /**
     * 释放锁单：订单取消或超时关闭后，商品回到在售
     */
    @Update("UPDATE product SET status = 1, version = version + 1 WHERE id = #{id} AND status = 2")
    int releaseLock(@Param("id") Long id);

    /**
     * 按期望状态更新，供下架等场景使用
     */
    @Update("UPDATE product SET status = #{target}, version = version + 1 "
            + "WHERE id = #{id} AND status = #{expect}")
    int updateStatus(@Param("id") Long id, @Param("expect") int expect, @Param("target") int target);

    /**
     * 确认售出：支付成功后，商品从「锁定」CAS 推进到「已售出」
     * 返回 0 表示商品当前不在锁定态（并发/重复回调安全）
     */
    @Update("UPDATE product SET status = 3, version = version + 1 WHERE id = #{id} AND status = 2")
    int markSold(@Param("id") Long id);
}
