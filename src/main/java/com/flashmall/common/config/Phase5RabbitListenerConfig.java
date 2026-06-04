package com.flashmall.common.config;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;



@Configuration
public class Phase5RabbitListenerConfig {

    @Bean("seckillRabbitListenerContainerFactory")
    public SimpleRabbitListenerContainerFactory seckillRabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter messageConverter,
            @Value("${flashmall.mq.seckill.concurrent-consumers:4}") int concurrentConsumers,
            @Value("${flashmall.mq.seckill.max-concurrent-consumers:12}") int maxConcurrentConsumers,
            @Value("${flashmall.mq.seckill.prefetch-count:20}") int prefetchCount
    ) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);

        // 第六阶段修复：消费者侧必须使用与 RabbitTemplate 相同的 JSON 转换器。
        // 否则 RabbitMQ 中的 JSON/byte[] 消息无法转换成 SeckillOrderMessage，消息会在业务代码执行前直接进入死信队列。
        factory.setMessageConverter(messageConverter);

        // 初始消费者数量。
        factory.setConcurrentConsumers(concurrentConsumers);

        // 高峰期最大消费者数量。
        factory.setMaxConcurrentConsumers(maxConcurrentConsumers);

        // 每个消费者最多预取多少条未 ACK 消息。
        // 太大：单消费者堆积过多，失败恢复慢。
        // 太小：吞吐不足。
        factory.setPrefetchCount(prefetchCount);

        // 手动 ACK：订单真正创建成功后再 ACK。
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);

        return factory;
    }
}
