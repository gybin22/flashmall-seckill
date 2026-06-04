package com.flashmall.failedmessage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flashmall.failedmessage.entity.FailedMessage;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/** 失败消息 Mapper，负责访问 failed_message 表。 */
public interface FailedMessageMapper extends BaseMapper<FailedMessage> {
    /** 重试一次后，把 retry_count 加 1，并更新状态和最近重试时间。 */
    @Update("UPDATE failed_message SET retry_count = retry_count + 1, status = #{status}, last_retry_time = NOW(), update_time = NOW() WHERE id = #{id}")
    int increaseRetryCount(@Param("id") Long id, @Param("status") Integer status);

    /** 根据失败消息 ID 更新状态和失败原因。 */
    @Update("UPDATE failed_message SET status = #{status}, error_reason = #{reason}, update_time = NOW() WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") Integer status, @Param("reason") String reason);

    /** 根据业务 messageId 更新状态，常用于消费者处理成功后标记 retry_success。 */
    @Update("UPDATE failed_message SET status = #{status}, update_time = NOW() WHERE message_id = #{messageId}")
    int updateStatusByMessageId(@Param("messageId") String messageId, @Param("status") Integer status);
}
