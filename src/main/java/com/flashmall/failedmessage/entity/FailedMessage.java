package com.flashmall.failedmessage.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 失败消息实体类，对应数据库 failed_message 表。保存死信消息，支持后台人工重试和排查。 */
@Data
@TableName("failed_message")
public class FailedMessage {
    /** 失败消息主键 ID。 */
    @TableId
    private Long id;
    /** 业务消息 ID，用于幂等和去重。 */
    private String messageId;
    /** 消息类型，例如 SECKILL_ORDER 表示秒杀下单消息。 */
    private String messageType;
    /** 消息原本来自哪个交换机。 */
    private String sourceExchange;
    /** 消息原本来自哪个队列。 */
    private String sourceQueue;
    /** 消息原本使用的路由键。 */
    private String routingKey;
    /** 原始消息体 JSON，用于人工排查或重新投递。 */
    private String payload;
    /** 失败原因，通常包含 RabbitMQ x-death 信息或业务异常信息。 */
    private String errorReason;
    /** 已人工重试次数。 */
    private Integer retryCount;
    /** 最大允许重试次数，超过后需要人工处理。 */
    private Integer maxRetryCount;
    /** 失败消息状态：0 等待重试，1 重试中，2 重试成功，3 重试失败，4 需要人工处理。 */
    private Integer status;
    /** 下次建议重试时间。 */
    private LocalDateTime nextRetryTime;
    /** 最近一次重试时间。 */
    private LocalDateTime lastRetryTime;
    /** 失败消息落库时间。 */
    private LocalDateTime createTime;
    /** 失败消息最近更新时间。 */
    private LocalDateTime updateTime;
}
