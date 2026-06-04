package com.flashmall.seckill.mq;

import com.flashmall.common.exception.BusinessException;
import com.flashmall.seckill.config.SeckillRabbitConfig;
import com.flashmall.seckill.service.SeckillOrderCreateService;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 秒杀订单消费者。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillOrderConsumer {
    private final SeckillOrderCreateService orderCreateService;

    @RabbitListener(
            queues = SeckillRabbitConfig.SECKILL_ORDER_QUEUE,
            containerFactory = "seckillRabbitListenerContainerFactory"
    )
    public void consume(SeckillOrderMessage seckillMessage, Message rawMessage, Channel channel) throws IOException {
        long deliveryTag = rawMessage.getMessageProperties().getDeliveryTag();
        try {
            orderCreateService.createOrderFromMessage(seckillMessage);
            channel.basicAck(deliveryTag, false);
        } catch (BusinessException e) {
            log.warn("秒杀消息业务处理失败，进入死信队列，messageId={}, reason={}", seckillMessage.getMessageId(), e.getMessage());
            channel.basicReject(deliveryTag, false);
        } catch (Exception e) {
            log.error("秒杀消息系统异常，进入死信队列，messageId={}", seckillMessage.getMessageId(), e);
            channel.basicReject(deliveryTag, false);
        }
    }
}
