package com.flashmall.failedmessage.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.flashmall.failedmessage.entity.FailedMessage;
import com.flashmall.failedmessage.vo.FailedMessageVO;
import org.springframework.amqp.core.Message;

/**
 * 失败消息业务接口。
 */
public interface FailedMessageService {
    /** 从 RabbitMQ 死信队列取到消息后，落库或更新 failed_message。 */
    void recordDeadLetter(Message message);

    /** 管理员人工重试，把 failed_message 中保存的 payload 重新投递到正常秒杀下单交换机。 */
    void manualRetry(Long id);

    /** 管理员把异常消息标记为人工处理。 */
    void markManualRequired(Long id, String reason);

    /** 消费者重试成功后，根据 messageId 把 failed_message 标记为成功。 */
    void markRetrySuccess(String messageId);

    /** 管理员分页查询失败消息，可按状态过滤。 */
    Page<FailedMessageVO> pageMessages(long pageNo, long pageSize, Integer status);

    /** 根据业务消息 ID 查询失败消息，用于去重。 */
    FailedMessage getByMessageId(String messageId);
}
