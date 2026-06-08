package com.flashmall.common.exception;

/**
 * 消息正在处理中异常。
 *
 * 当 RabbitMQ 重复投递消息时，如果 Redis 中的 messageId 状态还是 PROCESSING，
 * 说明这条消息可能正在被其他消费者处理，或者上一次消费过程中服务异常退出。
 *
 * 这类异常不应该直接进入死信队列，而应该让 RabbitMQ 重新投递。
 */
public class MessageProcessingException extends RuntimeException {

    public MessageProcessingException(String message) {
        super(message);
    }
}