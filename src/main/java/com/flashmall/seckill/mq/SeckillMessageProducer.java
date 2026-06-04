package com.flashmall.seckill.mq;

import com.flashmall.seckill.config.SeckillRabbitConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * 秒杀消息生产者。
 * 秒杀接口通过 Redis Lua 后，只投递消息并立即返回“排队中”，从而降低接口耗时。
 */
@Component
@RequiredArgsConstructor
public class SeckillMessageProducer {
    private final RabbitTemplate rabbitTemplate;

    public void sendCreateOrderMessage(SeckillOrderMessage message) {
        rabbitTemplate.convertAndSend(
                SeckillRabbitConfig.SECKILL_ORDER_EXCHANGE,
                SeckillRabbitConfig.SECKILL_ORDER_ROUTING_KEY,
                message
        );
    }
}
