package com.flashmall.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flashmall.product.entity.Product;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 商品 Mapper，负责访问 product 表。
 * BaseMapper 已经提供 selectById、insert、updateById 等通用方法。
 */
public interface ProductMapper extends BaseMapper<Product> {
    /**
     * 条件扣减普通库存。
     * WHERE stock >= quantity 是防止普通下单超卖的关键。
     */
    @Update("UPDATE product SET stock = stock - #{quantity}, update_time = NOW() " +
            "WHERE id = #{productId} AND status = 1 AND stock >= #{quantity}")
    int decreaseStock(@Param("productId") Long productId, @Param("quantity") Integer quantity);

    /** 回补普通库存，例如取消普通订单或取消秒杀活动释放未售库存。 */
    @Update("UPDATE product SET stock = stock + #{quantity}, update_time = NOW() WHERE id = #{productId}")
    int increaseStock(@Param("productId") Long productId, @Param("quantity") Integer quantity);
}
