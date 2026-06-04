package com.flashmall.order.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 订单实体类，对应数据库 order_info 表。普通订单和秒杀订单都会在这张表生成交易主记录。 */
@Data
@TableName("order_info")
public class OrderInfo {
    /** 订单主键 ID，数据库自增生成。 */
    @TableId
    private Long id;
    /** 业务订单号，对外展示和查询使用，具有唯一索引。 */
    private String orderNo;
    /** 下单用户 ID。 */
    private Long userId;
    /** 订单关联的商品 ID。 */
    private Long productId;
    /** 秒杀活动 ID。普通订单为空，秒杀订单有值。 */
    private Long activityId;
    /** 下单时的商品名称快照，避免商品改名影响历史订单展示。 */
    private String productName;
    /** 购买数量。普通订单可大于 1；秒杀订单通常为 1。 */
    private Integer quantity;
    /** 订单实际支付金额。普通订单用商品价；秒杀订单用秒杀价。 */
    private BigDecimal payAmount;
    /** 订单状态：0 待支付，1 已支付，2 已取消。 */
    private Integer orderStatus;
    /** 订单来源：0 普通订单，1 秒杀订单。 */
    private Integer sourceType;
    /** 支付时间，未支付时为空。 */
    private LocalDateTime payTime;
    /** 关闭/取消时间，未关闭时为空。 */
    private LocalDateTime closeTime;
    /** 订单创建时间。 */
    private LocalDateTime createTime;
    /** 订单最近更新时间。 */
    private LocalDateTime updateTime;
}
