package com.flashmall.failedmessage.service;

import com.flashmall.seckill.config.SeckillRabbitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 死信队列扫描器。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeadLetterConsumer {
    private final RabbitTemplate rabbitTemplate;
    private final FailedMessageService failedMessageService;

    /**
     * 每 5 秒扫描一次死信队列，每轮最多拉取 20 条，避免一次性取太多影响服务。
     */
    @Scheduled(fixedDelayString = "${flashmall.failed-message.scan-delay-ms:5000}")
    public void scanDeadLetterQueue() {
        int count = 0;
        while (count < 20) {
            Message message = rabbitTemplate.receive(SeckillRabbitConfig.SECKILL_ORDER_DLQ);
            if (message == null) {
                break;
            }
            try {
                failedMessageService.recordDeadLetter(message);
                count++;
            } catch (Exception e) {
                log.error("保存死信消息失败，message={}", message, e);
                break;
            }
        }
        if (count > 0) {
            log.warn("本轮扫描死信队列并落库 {} 条消息", count);
        }
    }
}
