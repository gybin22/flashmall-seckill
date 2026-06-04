package com.flashmall.seckill.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flashmall.common.exception.BusinessException;
import com.flashmall.failedmessage.service.FailedMessageService;
import com.flashmall.order.constant.OrderSourceType;
import com.flashmall.order.constant.OrderStatus;
import com.flashmall.order.entity.OrderInfo;
import com.flashmall.order.mapper.OrderMapper;
import com.flashmall.product.entity.Product;
import com.flashmall.product.mapper.ProductMapper;
import com.flashmall.seckill.constant.SeckillRedisKeys;
import com.flashmall.seckill.constant.SeckillResultStatus;
import com.flashmall.seckill.entity.SeckillActivity;
import com.flashmall.seckill.entity.SeckillOrder;
import com.flashmall.seckill.mapper.SeckillActivityMapper;
import com.flashmall.seckill.mapper.SeckillOrderMapper;
import com.flashmall.seckill.mq.SeckillOrderMessage;
import com.flashmall.seckill.service.SeckillOrderCreateService;
import com.flashmall.seckill.vo.SeckillResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 秒杀订单创建实现。
 * 该类只由 MQ 消费者调用，负责把“排队中”的秒杀请求真正落库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillOrderCreateServiceImpl implements SeckillOrderCreateService {
    private static final DateTimeFormatter ORDER_NO_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private static final Duration RESULT_EXPIRE = Duration.ofDays(1);
    private static final Duration MSG_IDEMPOTENT_EXPIRE = Duration.ofDays(1);

    private final SeckillActivityMapper activityMapper;
    private final SeckillOrderMapper seckillOrderMapper;
    private final ProductMapper productMapper;
    private final OrderMapper orderMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final FailedMessageService failedMessageService;

    /**
     * 消费消息并创建秒杀订单。
     *
     * 幂等设计：
     * 1. Redis messageId key 防止同一条 MQ 消息被重复处理。
     * 2. seckill_order 表 uk_user_activity 唯一索引防止同一用户重复下单。
     * 3. MySQL 条件扣库存防止数据库库存扣成负数。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createOrderFromMessage(SeckillOrderMessage message) {
        String msgKey = SeckillRedisKeys.messageKey(message.getMessageId());
        Boolean firstConsume = stringRedisTemplate.opsForValue()
                .setIfAbsent(msgKey, "PROCESSING", MSG_IDEMPOTENT_EXPIRE);
        if (Boolean.FALSE.equals(firstConsume)) {
            // RabbitMQ 至少一次投递语义下，重复消费是正常现象。重复消息直接忽略即可。
            return;
        }

        try {
            SeckillActivity activity = activityMapper.selectById(message.getActivityId());
            if (activity == null) {
                throw BusinessException.of("秒杀活动不存在");
            }

            // 数据库层再次检查是否已经生成过秒杀订单，避免 Redis 标记异常或消息重复导致重复订单。
            SeckillOrder exists = seckillOrderMapper.selectOne(new LambdaQueryWrapper<SeckillOrder>()
                    .eq(SeckillOrder::getActivityId, message.getActivityId())
                    .eq(SeckillOrder::getUserId, message.getUserId())
                    .last("LIMIT 1"));
            if (exists != null) {
                saveResult(message.getUserId(), message.getActivityId(), SeckillResultStatus.SUCCESS, exists.getOrderNo());
                stringRedisTemplate.opsForValue().set(msgKey, "DONE", MSG_IDEMPOTENT_EXPIRE);
                markFailedMessageSuccess(message.getMessageId());
                return;
            }

            int stockUpdated = activityMapper.decreaseAvailableStock(activity.getId());
            if (stockUpdated == 0) {
                rollbackRedisPreDeduct(message.getActivityId(), message.getUserId());
                saveResult(message.getUserId(), message.getActivityId(), SeckillResultStatus.FAIL, null);
                throw BusinessException.of("数据库库存不足");
            }

            Product product = productMapper.selectById(activity.getProductId());
            if (product == null || product.getStatus() == null || product.getStatus() != 1) {
                rollbackRedisPreDeduct(message.getActivityId(), message.getUserId());
                saveResult(message.getUserId(), message.getActivityId(), SeckillResultStatus.FAIL, null);
                throw BusinessException.of("活动商品不存在或已下架");
            }

            OrderInfo order = new OrderInfo();
            order.setOrderNo(generateOrderNo());
            order.setUserId(message.getUserId());
            order.setProductId(activity.getProductId());
            order.setActivityId(activity.getId());
            order.setProductName(product.getName());
            order.setQuantity(1);
            order.setPayAmount(activity.getSeckillPrice());
            order.setOrderStatus(OrderStatus.WAIT_PAY.getCode());
            order.setSourceType(OrderSourceType.SECKILL);
            orderMapper.insert(order);

            SeckillOrder seckillOrder = new SeckillOrder();
            seckillOrder.setUserId(message.getUserId());
            seckillOrder.setActivityId(activity.getId());
            seckillOrder.setProductId(activity.getProductId());
            seckillOrder.setOrderId(order.getId());
            seckillOrder.setOrderNo(order.getOrderNo());
            try {
                seckillOrderMapper.insert(seckillOrder);
            } catch (DuplicateKeyException e) {
                // 唯一索引兜底：如果并发下重复插入，事务回滚，避免产生脏订单。
                rollbackRedisPreDeduct(message.getActivityId(), message.getUserId());
                saveResult(message.getUserId(), message.getActivityId(), SeckillResultStatus.DUPLICATE, null);
                throw BusinessException.of("不能重复参与同一场秒杀");
            }

            saveResult(message.getUserId(), message.getActivityId(), SeckillResultStatus.SUCCESS, order.getOrderNo());
            stringRedisTemplate.opsForValue().set(msgKey, "DONE", MSG_IDEMPOTENT_EXPIRE);
            markFailedMessageSuccess(message.getMessageId());
        } catch (RuntimeException e) {
            // 当前事务会回滚。删除消息幂等 key 后，系统异常重试时仍能重新处理。
            stringRedisTemplate.delete(msgKey);
            throw e;
        }
    }

    private void rollbackRedisPreDeduct(Long activityId, Long userId) {
        stringRedisTemplate.opsForValue().increment(SeckillRedisKeys.stockKey(activityId));
        stringRedisTemplate.delete(SeckillRedisKeys.userKey(activityId, userId));
    }

    private void saveResult(Long userId, Long activityId, SeckillResultStatus status, String orderNo) {
        SeckillResultVO vo = new SeckillResultVO();
        vo.setUserId(userId);
        vo.setActivityId(activityId);
        vo.setStatus(status.getCode());
        vo.setMessage(status.getDesc());
        vo.setOrderNo(orderNo);
        try {
            stringRedisTemplate.opsForValue().set(SeckillRedisKeys.resultKey(activityId, userId), objectMapper.writeValueAsString(vo), RESULT_EXPIRE);
        } catch (JsonProcessingException e) {
            throw BusinessException.of("秒杀结果缓存失败");
        }
    }

    private void markFailedMessageSuccess(String messageId) {
        try {
            failedMessageService.markRetrySuccess(messageId);
        } catch (Exception e) {
            // failed_message 只是异常消息管理表，不能因为更新失败影响主交易链路提交。
            log.warn("更新 failed_message 重试成功状态失败，messageId={}", messageId, e);
        }
    }

    private String generateOrderNo() {
        int random = ThreadLocalRandom.current().nextInt(100000, 1000000);
        return "SK" + LocalDateTime.now().format(ORDER_NO_TIME_FORMATTER) + random;
    }
}
