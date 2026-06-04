package com.flashmall.order.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 订单展示 VO。VO 是后端返回给前端展示的数据对象。 */
@Data
public class OrderVO {
    /** 订单 ID。 */
    private Long id;
    /** 订单号。 */
    private String orderNo;
    /** 下单用户 ID。 */
    private Long userId;
    /** 商品 ID。 */
    private Long productId;
    /** 秒杀活动 ID，普通订单为空。 */
    private Long activityId;
    /** 商品名称快照。 */
    private String productName;
    /** 购买数量。 */
    private Integer quantity;
    /** 支付金额。 */
    private BigDecimal payAmount;
    /** 订单状态编码。 */
    private Integer orderStatus;
    /** 订单状态中文描述。 */
    private String orderStatusDesc;
    /** 订单来源：0 普通订单，1 秒杀订单。 */
    private Integer sourceType;
    /** 支付时间。 */
    private LocalDateTime payTime;
    /** 取消或关闭时间。 */
    private LocalDateTime closeTime;
    /** 下单时间。 */
    private LocalDateTime createTime;
}
