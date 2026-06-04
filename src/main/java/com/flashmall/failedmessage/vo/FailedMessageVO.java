package com.flashmall.failedmessage.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 失败消息展示 VO，供管理员后台查看和处理死信消息。 */
@Data
public class FailedMessageVO {
    /** 失败消息 ID。 */
    private Long id;
    /** 业务消息 ID。 */
    private String messageId;
    /** 消息类型。 */
    private String messageType;
    /** 失败原因。 */
    private String errorReason;
    /** 当前重试次数。 */
    private Integer retryCount;
    /** 最大重试次数。 */
    private Integer maxRetryCount;
    /** 失败消息状态。 */
    private Integer status;
    /** 原始消息 JSON。 */
    private String payload;
    /** 失败消息创建时间。 */
    private LocalDateTime createTime;
    /** 失败消息更新时间。 */
    private LocalDateTime updateTime;
}
