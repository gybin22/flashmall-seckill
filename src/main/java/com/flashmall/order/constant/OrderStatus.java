package com.flashmall.order.constant;

import lombok.Getter;

/**
 * 订单状态枚举。

 */
@Getter
public enum OrderStatus {
    /** 订单已创建，但尚未支付。 */
    WAIT_PAY(0, "待支付"),

    /** 用户已经模拟支付成功。 */
    PAID(1, "已支付"),

    /** 用户取消或系统关闭订单。 */
    CANCELED(2, "已取消");

    /** 存入数据库的状态码。 */
    private final int code;

    /** 给前端或日志展示的中文描述。 */
    private final String desc;

    OrderStatus(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
