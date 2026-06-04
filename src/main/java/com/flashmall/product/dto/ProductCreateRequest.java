package com.flashmall.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/** 管理员创建商品请求 DTO。 */
@Data
public class ProductCreateRequest {
    /** 商品名称，管理员创建商品时填写。 */
    @NotBlank(message = "商品名称不能为空")
    private String name;

    /** 商品描述，可为空。 */
    private String description;

    /** 商品普通价格，必须大于 0。 */
    @NotNull(message = "商品价格不能为空")
    @DecimalMin(value = "0.01", message = "商品价格必须大于0")
    private BigDecimal price;

    /** 商品普通库存，不能小于 0。 */
    @NotNull(message = "库存不能为空")
    @Min(value = 0, message = "库存不能小于0")
    private Integer stock;
}
