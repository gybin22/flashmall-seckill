package com.flashmall.seckill.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 秒杀活动展示 VO，包含数据库库存和 Redis 预热状态。 */
@Data
public class SeckillActivityVO {
    /** 秒杀活动 ID。 */
    private Long id;
    /** 商品 ID。 */
    private Long productId;
    /** 商品名称。 */
    private String productName;
    /** 商品原价。 */
    private BigDecimal originalPrice;
    /** 秒杀价格。 */
    private BigDecimal seckillPrice;
    /** 活动总库存。 */
    private Integer totalStock;
    /** 数据库剩余活动库存。 */
    private Integer availableStock;
    /** 活动开始时间。 */
    private LocalDateTime startTime;
    /** 活动结束时间。 */
    private LocalDateTime endTime;
    /** 活动状态。 */
    private Integer status;
    /** 是否已经预热到 Redis。 */
    private Boolean preheated;
    /** Redis 中当前秒杀库存值，用于展示预热和扣减效果。 */
    private String redisStock;
}
