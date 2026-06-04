package com.flashmall.seckill.mq;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 秒杀下单 MQ 消息对象。
 *
 * Redis + Lua 只负责快速判断资格和预扣库存，真正创建订单由消费者异步完成。
 * 生产者发送该对象，消费者根据该对象异步创建 order_info 和 seckill_order。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillOrderMessage implements Serializable {
    /** 消息唯一 ID，用于 Redis 消费幂等，防止同一条 MQ 消息重复创建订单。 */
    private String messageId;

    /** 参与秒杀的用户 ID。 */
    private Long userId;

    /** 秒杀活动 ID。 */
    private Long activityId;

    /** 秒杀商品 ID。 */
    private Long productId;

    /** 用户发起秒杀请求的时间字符串。 */
    private String requestTime;
}
