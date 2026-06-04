package com.flashmall.seckill.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 秒杀订单实体类，对应数据库 seckill_order 表。主要用于防重复下单和活动维度统计。 */
@Data
@TableName("seckill_order")
public class SeckillOrder {
    /** 秒杀订单主键 ID。 */
    @TableId
    private Long id;
    /** 秒杀成功的用户 ID。 */
    private Long userId;
    /** 秒杀活动 ID。 */
    private Long activityId;
    /** 秒杀商品 ID。 */
    private Long productId;
    /** 对应 order_info 表中的订单 ID。 */
    private Long orderId;
    /** 对应 order_info 表中的订单号。 */
    private String orderNo;
    /** 秒杀订单创建时间。 */
    private LocalDateTime createTime;
}
