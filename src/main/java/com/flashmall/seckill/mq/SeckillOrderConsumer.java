package com.flashmall.seckill.mq;

import com.flashmall.common.config.SeckillRabbitConfig;
import com.flashmall.common.exception.BusinessException;
import com.flashmall.common.exception.MessageProcessingException;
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
 *
 * 1. 使用 seckillRabbitListenerContainerFactory 专用消费容器。
 * 2. 消费并发数、最大并发数、prefetchCount 都可以在 application.yml 中配置。
 * 3. 订单创建成功后手动 ACK。
 * 4. 消费失败时拒绝消息，不重新入队，转入死信队列，由 DeadLetterConsumer 落库到 failed_message。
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

            // 业务处理成功，确认消息。
            channel.basicAck(deliveryTag, false);

        } catch (MessageProcessingException e) {
            // 消息正在处理中，不能 ACK，也不能进死信队列。
            // requeue = true 表示重新放回队列，后续再次投递。
            channel.basicNack(deliveryTag, false, true);

        } catch (BusinessException e) {
            // 明确的业务失败，例如数据库库存不足、重复下单等。
            // 这类问题通常重试也无法解决，可以拒绝并进入死信队列。
            channel.basicReject(deliveryTag, false);

        } catch (Exception e) {
            // 系统异常，例如数据库短暂不可用、网络异常等。
            // 重新入队，等待后续重试。
            channel.basicNack(deliveryTag, false, true);
        }
    }
}
