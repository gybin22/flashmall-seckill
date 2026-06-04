package com.flashmall.seckill.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 管理员创建秒杀活动请求 DTO。 */
@Data
public class CreateSeckillActivityRequest {
    /** 要参加秒杀的商品 ID。 */
    @NotNull
    private Long productId;

    /** 秒杀价格，必须大于 0。 */
    @NotNull
    @DecimalMin("0.01")
    private BigDecimal seckillPrice;

    /** 秒杀活动库存。创建活动时会从普通库存冻结该数量。 */
    @NotNull
    @Min(1)
    private Integer totalStock;

    /** 秒杀开始时间。 */
    @NotNull
    private LocalDateTime startTime;

    /** 秒杀结束时间，必须是未来时间。 */
    @NotNull
    @Future
    private LocalDateTime endTime;
}
