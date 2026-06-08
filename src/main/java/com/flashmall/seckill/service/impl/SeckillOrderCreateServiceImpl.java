package com.flashmall.seckill.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flashmall.common.exception.BusinessException;
import com.flashmall.common.exception.MessageProcessingException;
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
import com.flashmall.seckill.service.SeckillCompensationService;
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
    private static final Duration MSG_PROCESSING_EXPIRE = Duration.ofMinutes(2);
    private static final Duration MSG_SUCCESS_EXPIRE = Duration.ofDays(1);

    private final SeckillActivityMapper activityMapper;
    private final SeckillOrderMapper seckillOrderMapper;
    private final ProductMapper productMapper;
    private final OrderMapper orderMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final FailedMessageService failedMessageService;
    /**
     * Redis 预扣库存补偿服务。
     *
     * 注意：MQ 消费失败和死信队列扫描都可能触发补偿，
     * 必须统一走这个服务，避免 Redis 库存被重复 increment。
     */
    private final SeckillCompensationService compensationService;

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

        // 1. 先查询当前 messageId 的处理状态。
        //    目的：区分“已经成功处理”和“正在处理但尚未完成”。
        String currentStatus = stringRedisTemplate.opsForValue().get(msgKey);

        if ("DONE".equals(currentStatus)) {
            // 这条消息已经成功创建过订单。
            // RabbitMQ 重复投递时，直接返回即可。
            // 外层消费者会 basicAck，删除这次重复投递。
            return;
        }

        if ("PROCESSING".equals(currentStatus)) {
            // 有两种可能：
            // 1. 另一个消费者线程正在处理这条消息；
            // 2. 上一次消费时服务宕机，只留下了 PROCESSING 标记。
            //
            // 注意：这里不建议直接 return。
            // 如果直接 return，外层会 ACK，RabbitMQ 会删除消息。
            // 一旦前一次其实没有创建订单成功，就会造成消息丢失。
            throw new MessageProcessingException("消息正在处理中，稍后重试");
        }

        // 2. 尝试抢占这条消息的处理权。
        //setIfAbsent 是 Redis 原子操作，只有第一个消费者能写入成功。
        Boolean firstConsume = stringRedisTemplate.opsForValue()
                .setIfAbsent(msgKey, "PROCESSING", MSG_PROCESSING_EXPIRE);

        if (Boolean.FALSE.equals(firstConsume)) {
            // 极端并发下，可能刚查询时没有状态，但另一个线程已经抢先写入 PROCESSING。
            // 这里重新抛出可重试异常，让 MQ 稍后重新投递。
            throw new MessageProcessingException("消息已被其他消费者抢先处理，稍后重试");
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
                stringRedisTemplate.opsForValue().set(msgKey, "DONE", MSG_SUCCESS_EXPIRE);
                markFailedMessageSuccess(message.getMessageId());
                return;
            }

            int stockUpdated = activityMapper.decreaseAvailableStock(activity.getId());
            if (stockUpdated == 0) {
                // MySQL 条件扣减失败，说明订单不会创建成功。
                // 此时 Redis Lua 已经预扣过库存，所以要回补 Redis。
                // 这里必须走统一补偿服务，和死信队列扫描共用同一个 compensateKey，防止重复回补。
                compensationService.compensateRedisOnce(
                        message.getMessageId(),
                        message.getActivityId(),
                        message.getUserId(),
                        "MySQL 秒杀库存不足"
                );
                throw BusinessException.of("数据库库存不足");
            }

            Product product = productMapper.selectById(activity.getProductId());
            if (product == null || product.getStatus() == null || product.getStatus() != 1) {
                // 活动商品异常，当前事务会回滚 MySQL 扣减；Redis 预扣需要补偿一次。
                compensationService.compensateRedisOnce(
                        message.getMessageId(),
                        message.getActivityId(),
                        message.getUserId(),
                        "活动商品不存在或已下架"
                );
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
                // 唯一索引兜底：如果并发下重复插入，当前事务会回滚订单和 MySQL 库存扣减。
                // Redis 预扣同样需要补偿，但必须幂等，避免死信扫描再次回补。
                compensationService.compensateRedisOnce(
                        message.getMessageId(),
                        message.getActivityId(),
                        message.getUserId(),
                        "同一用户同一活动重复插入秒杀订单"
                );
                saveResult(message.getUserId(), message.getActivityId(), SeckillResultStatus.DUPLICATE, null);
                throw BusinessException.of("不能重复参与同一场秒杀");
            }

            saveResult(message.getUserId(), message.getActivityId(), SeckillResultStatus.SUCCESS, order.getOrderNo());
            stringRedisTemplate.opsForValue().set(msgKey, "DONE", MSG_SUCCESS_EXPIRE);
            markFailedMessageSuccess(message.getMessageId());
        } catch (RuntimeException e) {
            // 当前事务会回滚。删除消息幂等 key 后，系统异常重试时仍能重新处理。
            stringRedisTemplate.delete(msgKey);
            throw e;
        }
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
