package com.flashmall.order.constant;

/**
 * 订单来源常量。
 */
public class OrderSourceType {
    /** 普通电商下单。 */
    public static final int NORMAL = 0;

    /** 秒杀活动下单。 */
    public static final int SECKILL = 1;

    /** 工具类不允许 new。 */
    private OrderSourceType() {
    }
}
