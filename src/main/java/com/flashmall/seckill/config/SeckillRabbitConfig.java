package com.flashmall.seckill.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * 秒杀 RabbitMQ 拓扑配置类。
 */
@Configuration
public class SeckillRabbitConfig {
    /** 正常秒杀下单交换机，生产者把消息发到这里。 */
    public static final String SECKILL_ORDER_EXCHANGE = "flashmall.seckill.order.exchange";

    /** 正常秒杀订单创建队列，消费者从这里取消息创建订单。 */
    public static final String SECKILL_ORDER_QUEUE = "flashmall.seckill.order.queue";

    /** 正常消息路由键，交换机根据该值把消息路由到正常队列。 */
    public static final String SECKILL_ORDER_ROUTING_KEY = "flashmall.seckill.order.create";

    /** 死信交换机，消费失败且不重新入队的消息会被转发到这里。 */
    public static final String SECKILL_ORDER_DLX = "flashmall.seckill.order.dlx";

    /** 死信队列，保存无法正常消费的秒杀消息。 */
    public static final String SECKILL_ORDER_DLQ = "flashmall.seckill.order.dlq";

    /** 死信路由键，死信交换机根据该值把消息路由到死信队列。 */
    public static final String SECKILL_ORDER_DLQ_ROUTING_KEY = "flashmall.seckill.order.dead";

    /**
     * 秒杀下单交换机。
     * Controller 不直接创建订单，而是把通过 Redis 校验的请求投递到这个交换机。
     */
    @Bean
    public DirectExchange seckillOrderExchange() {
        return new DirectExchange(SECKILL_ORDER_EXCHANGE, true, false);
    }

    /**
     * 死信交换机。
     * 消费者处理失败并 reject 后，消息会进入死信队列，方便后续排查和补偿。
     */
    @Bean
    public DirectExchange seckillOrderDeadLetterExchange() {
        return new DirectExchange(SECKILL_ORDER_DLX, true, false);
    }

    /**
     * 秒杀订单创建队列。
     * x-dead-letter-* 参数用于把被拒绝且不重新入队的消息转发到死信交换机。
     */
    @Bean
    public Queue seckillOrderQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", SECKILL_ORDER_DLX);
        args.put("x-dead-letter-routing-key", SECKILL_ORDER_DLQ_ROUTING_KEY);
        return new Queue(SECKILL_ORDER_QUEUE, true, false, false, args);
    }

    /** 死信队列，保存异常消息，后续由 DeadLetterConsumer 扫描落库。 */
    @Bean
    public Queue seckillOrderDeadLetterQueue() {
        return new Queue(SECKILL_ORDER_DLQ, true);
    }

    /** 把正常队列绑定到正常交换机，路由键为 flashmall.seckill.order.create。 */
    @Bean
    public Binding seckillOrderBinding() {
        return BindingBuilder.bind(seckillOrderQueue())
                .to(seckillOrderExchange())
                .with(SECKILL_ORDER_ROUTING_KEY);
    }

    /** 把死信队列绑定到死信交换机，路由键为 flashmall.seckill.order.dead。 */
    @Bean
    public Binding seckillOrderDeadLetterBinding() {
        return BindingBuilder.bind(seckillOrderDeadLetterQueue())
                .to(seckillOrderDeadLetterExchange())
                .with(SECKILL_ORDER_DLQ_ROUTING_KEY);
    }

    /**
     * JSON 消息转换器。
     * 生产者发送对象时转成 JSON，消费者接收 JSON 时转回 Java 对象。
     */
    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    /**
     * RabbitTemplate 是发送 MQ 消息的工具类。
     * mandatory=true 表示消息路由失败时可以触发返回机制，方便后续扩展失败补偿。
     */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(messageConverter);
        rabbitTemplate.setMandatory(true);
        return rabbitTemplate;
    }
}
