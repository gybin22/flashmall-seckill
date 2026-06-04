package com.flashmall.failedmessage.constant;

import lombok.Getter;

/**
 * failed_message 表状态枚举。
 *
 * 死信消息进入 failed_message 后，不是只保存一下就结束，
 * 后续还要支持人工重试、重试成功、重试失败、超过次数后人工处理。
 */
@Getter
public enum FailedMessageStatus {
    /** 等待管理员或定时任务重试。 */
    WAIT_RETRY(0, "等待重试"),

    /** 当前正在重新投递到 MQ。 */
    RETRYING(1, "重试投递中"),

    /** 重试投递成功。注意：投递成功不等于业务一定最终成功，仍需消费者处理。 */
    RETRY_SUCCESS(2, "重试成功"),

    /** 本次重试失败，但还没超过最大重试次数。 */
    RETRY_FAILED(3, "重试失败"),

    /** 超过最大重试次数，需要人工检查数据。 */
    MANUAL_REQUIRED(4, "超过重试次数，需人工处理");

    /** 存入数据库的状态码。 */
    private final int code;

    /** 状态中文描述。 */
    private final String desc;

    FailedMessageStatus(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
