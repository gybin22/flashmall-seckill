package com.flashmall.failedmessage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flashmall.common.config.SeckillRabbitConfig;
import com.flashmall.common.exception.BusinessException;
import com.flashmall.failedmessage.constant.FailedMessageStatus;
import com.flashmall.failedmessage.entity.FailedMessage;
import com.flashmall.failedmessage.mapper.FailedMessageMapper;
import com.flashmall.failedmessage.service.FailedMessageService;
import com.flashmall.failedmessage.vo.FailedMessageVO;
import com.flashmall.seckill.mq.SeckillOrderMessage;
import com.flashmall.seckill.service.SeckillCompensationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 死信消息服务。
 * 负责把 RabbitMQ 死信队列中的消息保存到 failed_message 表，并提供后台人工重试能力。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FailedMessageServiceImpl implements FailedMessageService {
    private static final int DEFAULT_MAX_RETRY_COUNT = 3;
    private final FailedMessageMapper failedMessageMapper;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    /**
     * 统一 Redis 补偿服务。
     *
     * 死信消息落库和 MQ 消费者业务失败都可能触发 Redis 回补，
     * 必须共用同一套幂等逻辑，避免同一条 messageId 重复加库存。
     */
    private final SeckillCompensationService compensationService;
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordDeadLetter(Message message) {
        String payload = new String(message.getBody(), StandardCharsets.UTF_8);
        String messageId = parseMessageId(payload);
        String reason = buildReason(message);

        FailedMessage exists = getByMessageId(messageId);
        if (exists == null) {
            FailedMessage failedMessage = new FailedMessage();
            failedMessage.setMessageId(messageId);
            failedMessage.setMessageType("SECKILL_ORDER");
            failedMessage.setSourceExchange(SeckillRabbitConfig.SECKILL_ORDER_EXCHANGE);
            failedMessage.setSourceQueue(SeckillRabbitConfig.SECKILL_ORDER_QUEUE);
            failedMessage.setRoutingKey(SeckillRabbitConfig.SECKILL_ORDER_ROUTING_KEY);
            failedMessage.setPayload(payload);
            failedMessage.setErrorReason(reason);
            failedMessage.setRetryCount(0);
            failedMessage.setMaxRetryCount(DEFAULT_MAX_RETRY_COUNT);
            failedMessage.setStatus(FailedMessageStatus.WAIT_RETRY.getCode());
            failedMessage.setNextRetryTime(LocalDateTime.now());
            failedMessageMapper.insert(failedMessage);

            // 第一次进入死信队列也要尝试补偿。
            // 旧代码在这里直接 return，会导致第一次死信只落库、不回补 Redis。
            compensateRedisIfNecessary(payload, reason);
            return;
        }

        if (FailedMessageStatus.RETRY_SUCCESS.getCode() == exists.getStatus()) {
            log.info("死信消息已重试成功，忽略重复死信，messageId={}", messageId);
            return;
        }

        int status = exists.getRetryCount() >= exists.getMaxRetryCount()
                ? FailedMessageStatus.MANUAL_REQUIRED.getCode()
                : FailedMessageStatus.WAIT_RETRY.getCode();
        exists.setPayload(payload);
        exists.setErrorReason(reason);
        exists.setStatus(status);
        exists.setUpdateTime(LocalDateTime.now());
        failedMessageMapper.updateById(exists);

        // 死信消息落库或更新后，尝试做 Redis 库存补偿。
        // 补偿服务内部使用 seckill:compensate:{messageId} 保证幂等，
        // 即使 MQ 消费者已经补偿过，这里也不会重复加库存。
        compensateRedisIfNecessary(payload, reason);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void manualRetry(Long id) {
        FailedMessage failedMessage = failedMessageMapper.selectById(id);
        if (failedMessage == null) {
            throw BusinessException.of("失败消息不存在");
        }
        if (FailedMessageStatus.RETRY_SUCCESS.getCode() == failedMessage.getStatus()) {
            throw BusinessException.of("该消息已经重试成功，无需重复投递");
        }
        if (failedMessage.getRetryCount() >= failedMessage.getMaxRetryCount()) {
            failedMessageMapper.updateStatus(id, FailedMessageStatus.MANUAL_REQUIRED.getCode(), "超过最大重试次数，请人工处理");
            throw BusinessException.of("已超过最大重试次数，请人工处理");
        }

        SeckillOrderMessage orderMessage = parsePayload(failedMessage.getPayload());
        try {
            rabbitTemplate.convertAndSend(
                    SeckillRabbitConfig.SECKILL_ORDER_EXCHANGE,
                    SeckillRabbitConfig.SECKILL_ORDER_ROUTING_KEY,
                    orderMessage
            );
            failedMessageMapper.increaseRetryCount(id, FailedMessageStatus.RETRYING.getCode());
        } catch (RuntimeException e) {
            failedMessageMapper.updateStatus(id, FailedMessageStatus.WAIT_RETRY.getCode(), "人工重试投递失败：" + e.getMessage());
            throw e;
        }
    }

    @Override
    public void markManualRequired(Long id, String reason) {
        int updated = failedMessageMapper.updateStatus(id, FailedMessageStatus.MANUAL_REQUIRED.getCode(), reason);
        if (updated == 0) {
            throw BusinessException.of("失败消息不存在");
        }
    }

    @Override
    public void markRetrySuccess(String messageId) {
        if (messageId == null || messageId.isBlank()) {
            return;
        }
        failedMessageMapper.updateStatusByMessageId(messageId, FailedMessageStatus.RETRY_SUCCESS.getCode());
    }

    @Override
    public Page<FailedMessageVO> pageMessages(long pageNo, long pageSize, Integer status) {
        LambdaQueryWrapper<FailedMessage> wrapper = new LambdaQueryWrapper<FailedMessage>()
                .eq(status != null, FailedMessage::getStatus, status)
                .orderByDesc(FailedMessage::getCreateTime);
        Page<FailedMessage> page = failedMessageMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        Page<FailedMessageVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<FailedMessageVO> records = page.getRecords().stream().map(this::toVO).toList();
        voPage.setRecords(records);
        return voPage;
    }

    @Override
    public FailedMessage getByMessageId(String messageId) {
        if (messageId == null || messageId.isBlank()) {
            return null;
        }
        return failedMessageMapper.selectOne(new LambdaQueryWrapper<FailedMessage>()
                .eq(FailedMessage::getMessageId, messageId)
                .last("LIMIT 1"));
    }

    private String parseMessageId(String payload) {
        try {
            return objectMapper.readValue(payload, SeckillOrderMessage.class).getMessageId();
        } catch (Exception e) {
            return "UNKNOWN-" + Math.abs(payload.hashCode());
        }
    }

    private SeckillOrderMessage parsePayload(String payload) {
        try {
            return objectMapper.readValue(payload, SeckillOrderMessage.class);
        } catch (JsonProcessingException e) {
            throw BusinessException.of("失败消息 payload 不是合法秒杀消息");
        }
    }

    private String buildReason(Message message) {
        Map<String, Object> headers = message.getMessageProperties().getHeaders();
        Object xDeath = headers.get("x-death");
        if (xDeath != null) {
            return "消息进入死信队列，x-death=" + xDeath;
        }
        return "消息进入死信队列";
    }

    private FailedMessageVO toVO(FailedMessage message) {
        FailedMessageVO vo = new FailedMessageVO();
        BeanUtils.copyProperties(message, vo);
        return vo;
    }

    /**
     * 死信消息 Redis 补偿入口。
     *
     * 这里只负责解析 payload，然后调用统一补偿服务。
     * 真正的“是否需要回补、是否已经回补过、订单是否已存在”等判断，
     * 都放在 SeckillCompensationService 中，避免多个类各自实现导致重复补偿。
     */
    private void compensateRedisIfNecessary(String payload, String reason) {
        SeckillOrderMessage orderMessage;
        try {
            orderMessage = objectMapper.readValue(payload, SeckillOrderMessage.class);
        } catch (Exception e) {
            log.warn("死信消息 payload 解析失败，跳过 Redis 补偿，payload={}", payload, e);
            return;
        }

        compensationService.compensateRedisOnce(
                orderMessage.getMessageId(),
                orderMessage.getActivityId(),
                orderMessage.getUserId(),
                reason
        );
    }
}
