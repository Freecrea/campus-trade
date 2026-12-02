package com.campus.trade.modules.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.trade.modules.order.domain.TradeOrder;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface TradeOrderMapper extends BaseMapper<TradeOrder> {

    /**
     * 带状态校验的更新：只有当前状态符合预期才允许流转，防止并发下状态乱跳
     */
    @Update("UPDATE trade_order SET status = #{target}, version = version + 1 "
            + "WHERE order_no = #{orderNo} AND status = #{expect}")
    int updateStatus(@Param("orderNo") String orderNo,
                     @Param("expect") int expect,
                     @Param("target") int target);

    /**
     * 支付成功：0 -> 1，并记录支付时间
     */
    @Update("UPDATE trade_order SET status = 1, pay_time = NOW(), version = version + 1 "
            + "WHERE order_no = #{orderNo} AND status = 0")
    int markPaid(@Param("orderNo") String orderNo);
}
