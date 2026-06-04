package com.flashmall.seckill.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 秒杀活动实体类，对应数据库 seckill_activity 表。保存活动价格、库存、时间和状态。 */
@Data
@TableName("seckill_activity")
public class SeckillActivity {
    /** 秒杀活动主键 ID。 */
    @TableId
    private Long id;
    /** 参加秒杀的商品 ID。 */
    private Long productId;
    /** 秒杀价，通常低于商品原价。 */
    private BigDecimal seckillPrice;
    /** 活动总库存。创建活动时从 product.stock 冻结出来。 */
    private Integer totalStock;
    /** 数据库中的活动剩余库存。Redis 预扣成功后，消费者还会扣减该字段做最终兜底。 */
    private Integer availableStock;
    /** 秒杀开始时间。开始前用户不能参与。 */
    private LocalDateTime startTime;
    /** 秒杀结束时间。结束后用户不能参与。 */
    private LocalDateTime endTime;
    /** 活动状态。1 启用；0 取消或禁用。 */
    private Integer status;
    /** 活动创建时间。 */
    private LocalDateTime createTime;
    /** 活动最近更新时间。 */
    private LocalDateTime updateTime;
}
