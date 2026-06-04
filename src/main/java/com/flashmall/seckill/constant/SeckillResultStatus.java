package com.flashmall.seckill.constant;

import lombok.Getter;

/**
 * 秒杀结果状态枚举。
 *
 * 秒杀接口是异步下单：接口先返回“排队中”，订单由 MQ 消费者创建。
 * 因此前端需要查询 resultKey 中保存的状态，判断最终成功还是失败。
 */
@Getter
public enum SeckillResultStatus {
    /** Redis Lua 已预扣成功，MQ 消息已发送，等待消费者创建订单。 */
    PROCESSING(0, "排队中"),

    /** 消费者成功扣 MySQL 秒杀库存，并创建 order_info 与 seckill_order。 */
    SUCCESS(1, "秒杀成功"),

    /** 业务处理失败的通用状态。 */
    FAIL(2, "秒杀失败"),

    /** Redis 库存不足或数据库库存不足。 */
    STOCK_NOT_ENOUGH(3, "库存不足"),

    /** 同一用户重复参与同一活动。 */
    DUPLICATE(4, "重复参与"),

    /** 管理员还没有把活动库存预热到 Redis。 */
    NOT_PREHEATED(5, "活动未预热");

    /** 存入 Redis 结果缓存或返回给前端的状态码。 */
    private final int code;

    /** 状态中文描述。 */
    private final String desc;

    SeckillResultStatus(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
