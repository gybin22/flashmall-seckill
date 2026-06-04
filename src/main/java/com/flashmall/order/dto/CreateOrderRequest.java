package com.flashmall.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 普通下单请求 DTO。 */
@Data
public class CreateOrderRequest {
    /** 要购买的商品 ID。 */
    @NotNull(message = "商品ID不能为空")
    private Long productId;

    /** 购买数量，必须大于 0。 */
    @NotNull(message = "购买数量不能为空")
    @Min(value = 1, message = "购买数量必须大于0")
    private Integer quantity;
}
