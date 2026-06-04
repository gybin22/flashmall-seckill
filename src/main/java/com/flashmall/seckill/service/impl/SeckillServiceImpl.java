package com.flashmall.seckill.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flashmall.common.exception.BusinessException;
import com.flashmall.product.entity.Product;
import com.flashmall.product.mapper.ProductMapper;
import com.flashmall.product.service.ProductCacheService;
import com.flashmall.seckill.constant.SeckillRedisKeys;
import com.flashmall.seckill.constant.SeckillResultStatus;
import com.flashmall.seckill.dto.CreateSeckillActivityRequest;
import com.flashmall.seckill.entity.SeckillActivity;
import com.flashmall.seckill.entity.SeckillOrder;
import com.flashmall.seckill.mapper.SeckillActivityMapper;
import com.flashmall.seckill.mapper.SeckillOrderMapper;
import com.flashmall.seckill.mq.SeckillMessageProducer;
import com.flashmall.seckill.mq.SeckillOrderMessage;
import com.flashmall.seckill.service.SeckillActivityCacheService;
import com.flashmall.seckill.service.SeckillService;
import com.flashmall.seckill.vo.SeckillActivityVO;
import com.flashmall.seckill.vo.SeckillResponse;
import com.flashmall.seckill.vo.SeckillResultVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 秒杀入口服务。
 */
@Service
@RequiredArgsConstructor
public class SeckillServiceImpl implements SeckillService {
    private static final long USER_MARK_EXPIRE_SECONDS = 24 * 60 * 60L;
    private static final Duration RESULT_EXPIRE = Duration.ofDays(1);

    private final SeckillActivityMapper activityMapper;
    private final SeckillOrderMapper seckillOrderMapper;
    private final ProductMapper productMapper;
    private final ProductCacheService productCacheService;
    private final SeckillActivityCacheService activityCacheService;
    private final StringRedisTemplate stringRedisTemplate;
    private final DefaultRedisScript<Long> seckillScript;
    private final ObjectMapper objectMapper;
    private final SeckillMessageProducer messageProducer;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeckillActivityVO createActivity(CreateSeckillActivityRequest request) {
        if (!request.getEndTime().isAfter(request.getStartTime())) {
            throw BusinessException.of("结束时间必须晚于开始时间");
        }
        Product product = productMapper.selectById(request.getProductId());
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw BusinessException.of("商品不存在或已下架");
        }

        // 一致性增强：创建活动时先冻结普通库存。
        // 这一步把 product.stock 的一部分转移为 seckill_activity.available_stock。
        int frozen = productMapper.decreaseStock(request.getProductId(), request.getTotalStock());
        if (frozen == 0) {
            throw BusinessException.of("普通库存不足，无法冻结秒杀库存");
        }
        // 冻结库存后商品详情缓存中的 stock 已经不准确，必须删除。
        productCacheService.evictProduct(request.getProductId());

        SeckillActivity activity = new SeckillActivity();
        activity.setProductId(request.getProductId());
        activity.setSeckillPrice(request.getSeckillPrice());
        activity.setTotalStock(request.getTotalStock());
        activity.setAvailableStock(request.getTotalStock());
        activity.setStartTime(request.getStartTime());
        activity.setEndTime(request.getEndTime());
        activity.setStatus(1);
        activityMapper.insert(activity);

        // 主动写入活动实体缓存，后续秒杀请求可直接命中 Redis。
        activityCacheService.cacheActivity(activity, cacheTtl(activity));
        return toActivityVO(activity, product);
    }

    @Override
    public SeckillActivityVO getActivity(Long activityId) {
        SeckillActivity activity = selectActivity(activityId);
        Product product = productCacheService.getProductById(activity.getProductId());
        return toActivityVO(activity, product);
    }

    /**
     * 管理员取消活动并释放未售出的秒杀库存。
     *
     * 释放数量使用 available_stock，已经卖出的库存不会回补到普通库存。
     * 取消后删除 Redis 秒杀库存、活动展示缓存和活动实体缓存。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeckillActivityVO cancelActivity(Long activityId) {
        SeckillActivity activity = selectActivityFromDb(activityId);
        if (activity.getStatus() == null || activity.getStatus() != 1) {
            throw BusinessException.of("活动已停用或不存在");
        }
        int updated = activityMapper.disableActivity(activityId);
        if (updated == 0) {
            throw BusinessException.of("活动状态已变化，请刷新后重试");
        }
        if (activity.getAvailableStock() != null && activity.getAvailableStock() > 0) {
            productMapper.increaseStock(activity.getProductId(), activity.getAvailableStock());
            productCacheService.evictProduct(activity.getProductId());
        }

        // 活动取消后相关缓存必须删除，否则用户可能继续看到可秒杀或可预热状态。
        stringRedisTemplate.delete(SeckillRedisKeys.stockKey(activityId));
        stringRedisTemplate.delete(SeckillRedisKeys.activityKey(activityId));
        activityCacheService.evictActivity(activityId);

        SeckillActivity latest = selectActivityFromDb(activityId);
        Product product = productMapper.selectById(latest.getProductId());
        return toActivityVO(latest, product);
    }

    /**
     * 活动预热：把 MySQL 中的秒杀库存提前加载到 Redis。
     * 秒杀请求进来后优先访问 Redis，避免高并发直接打到 MySQL。
     */
    @Override
    public SeckillActivityVO preheatActivity(Long activityId) {
        SeckillActivity activity = selectActivityFromDb(activityId);
        if (activity.getStatus() == null || activity.getStatus() != 1) {
            throw BusinessException.of("活动未启用，不能预热");
        }
        Product product = productMapper.selectById(activity.getProductId());
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw BusinessException.of("活动商品不存在或已下架");
        }

        Duration ttl = cacheTtl(activity);
        stringRedisTemplate.opsForValue().set(
                SeckillRedisKeys.stockKey(activityId),
                String.valueOf(activity.getAvailableStock()),
                ttl
        );
        try {
            // 展示缓存保存 VO，方便活动详情直接展示商品名、原价等聚合字段。
            stringRedisTemplate.opsForValue().set(
                    SeckillRedisKeys.activityKey(activityId),
                    objectMapper.writeValueAsString(toActivityVO(activity, product)),
                    ttl
            );
        } catch (JsonProcessingException e) {
            throw BusinessException.of("活动缓存序列化失败");
        }
        // 实体缓存保存 Entity，供秒杀入口校验活动状态和时间使用。
        activityCacheService.cacheActivity(activity, ttl);
        return toActivityVO(activity, product);
    }

    /**
     * 异步秒杀入口。
     *
     * 核心流程：
     * 1. 校验活动是否存在、是否在有效时间内。
     * 2. 执行 Redis Lua，原子完成库存判断、重复参与判断和 Redis 库存预扣。
     * 3. 预扣成功后写入“排队中”结果缓存。
     * 4. 发送 MQ 消息，由消费者异步创建订单。
     * 5. 接口立即返回“排队中”，不等待数据库写入完成。
     */
    @Override
    public SeckillResponse seckill(Long userId, Long activityId) {
        SeckillActivity activity = selectActivity(activityId);
        checkActivityAvailable(activity);

        String stockKey = SeckillRedisKeys.stockKey(activityId);
        String userKey = SeckillRedisKeys.userKey(activityId, userId);
        Long code = stringRedisTemplate.execute(
                seckillScript,
                List.of(stockKey, userKey),
                String.valueOf(userId),
                String.valueOf(USER_MARK_EXPIRE_SECONDS)
        );
        if (code == null) {
            throw BusinessException.of("秒杀脚本执行失败");
        }
        if (code == 1L) {
            saveResult(userId, activityId, SeckillResultStatus.STOCK_NOT_ENOUGH, null);
            throw BusinessException.of("库存不足");
        }
        if (code == 2L) {
            saveResult(userId, activityId, SeckillResultStatus.DUPLICATE, null);
            throw BusinessException.of("不能重复参与同一场秒杀");
        }
        if (code == 3L) {
            saveResult(userId, activityId, SeckillResultStatus.NOT_PREHEATED, null);
            throw BusinessException.of("活动未预热，请先调用预热接口");
        }

        String messageId = UUID.randomUUID().toString();
        SeckillOrderMessage message = new SeckillOrderMessage(
                messageId,
                userId,
                activityId,
                activity.getProductId(),
                LocalDateTime.now().toString()
        );

        try {
            // 先写排队中，再发 MQ。这样用户马上查询结果时不会误判为失败。
            saveResult(userId, activityId, SeckillResultStatus.PROCESSING, null);
            messageProducer.sendCreateOrderMessage(message);
            return new SeckillResponse(SeckillResultStatus.PROCESSING.getCode(), "秒杀请求已受理，正在排队创建订单", null);
        } catch (RuntimeException ex) {
            // 如果 MQ 发送失败，要回补 Redis 库存并删除用户标记，否则用户会被永久占住库存。
            rollbackRedisPreDeduct(activityId, userId);
            saveResult(userId, activityId, SeckillResultStatus.FAIL, null);
            throw BusinessException.of("秒杀请求入队失败，请稍后重试");
        }
    }

    /**
     * 查询秒杀结果。
     * 异步链路中，刚请求完秒杀通常返回 PROCESSING；消费者创建订单后会更新为 SUCCESS。
     */
    @Override
    public SeckillResultVO getResult(Long userId, Long activityId) {
        String value = stringRedisTemplate.opsForValue().get(SeckillRedisKeys.resultKey(activityId, userId));
        if (value != null) {
            try {
                return objectMapper.readValue(value, SeckillResultVO.class);
            } catch (JsonProcessingException e) {
                throw BusinessException.of("秒杀结果反序列化失败");
            }
        }

        // Redis 结果过期或丢失时，从 MySQL 秒杀订单表兜底查询。
        SeckillOrder seckillOrder = seckillOrderMapper.selectOne(new LambdaQueryWrapper<SeckillOrder>()
                .eq(SeckillOrder::getActivityId, activityId)
                .eq(SeckillOrder::getUserId, userId)
                .last("LIMIT 1"));
        if (seckillOrder != null) {
            SeckillResultVO vo = buildResult(userId, activityId, SeckillResultStatus.SUCCESS, seckillOrder.getOrderNo());
            saveResult(vo);
            return vo;
        }
        return buildResult(userId, activityId, SeckillResultStatus.FAIL, null);
    }

    private void rollbackRedisPreDeduct(Long activityId, Long userId) {
        stringRedisTemplate.opsForValue().increment(SeckillRedisKeys.stockKey(activityId));
        stringRedisTemplate.delete(SeckillRedisKeys.userKey(activityId, userId));
    }

    private void checkActivityAvailable(SeckillActivity activity) {
        LocalDateTime now = LocalDateTime.now();
        if (activity.getStatus() == null || activity.getStatus() != 1) {
            throw BusinessException.of("活动未启用");
        }
        if (now.isBefore(activity.getStartTime())) {
            throw BusinessException.of("活动未开始");
        }
        if (!now.isBefore(activity.getEndTime())) {
            throw BusinessException.of("活动已结束");
        }
    }

    /** 秒杀入口优先查 Redis 活动实体缓存，缓存未命中时回源 MySQL。 */
    private SeckillActivity selectActivity(Long activityId) {
        SeckillActivity activity = activityCacheService.getActivityById(activityId);
        if (activity == null) {
            throw BusinessException.of("秒杀活动不存在");
        }
        return activity;
    }

    /** 管理员修改活动状态时直接查库，避免使用到旧缓存。 */
    private SeckillActivity selectActivityFromDb(Long activityId) {
        SeckillActivity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw BusinessException.of("秒杀活动不存在");
        }
        return activity;
    }

    private Duration cacheTtl(SeckillActivity activity) {
        long seconds = Duration.between(LocalDateTime.now(), activity.getEndTime()).getSeconds();
        return Duration.ofSeconds(Math.max(seconds, 60));
    }

    private void saveResult(Long userId, Long activityId, SeckillResultStatus status, String orderNo) {
        saveResult(buildResult(userId, activityId, status, orderNo));
    }

    private void saveResult(SeckillResultVO result) {
        try {
            stringRedisTemplate.opsForValue().set(
                    SeckillRedisKeys.resultKey(result.getActivityId(), result.getUserId()),
                    objectMapper.writeValueAsString(result),
                    RESULT_EXPIRE
            );
        } catch (JsonProcessingException e) {
            throw BusinessException.of("秒杀结果缓存失败");
        }
    }

    private SeckillResultVO buildResult(Long userId, Long activityId, SeckillResultStatus status, String orderNo) {
        SeckillResultVO vo = new SeckillResultVO();
        vo.setUserId(userId);
        vo.setActivityId(activityId);
        vo.setStatus(status.getCode());
        vo.setMessage(status.getDesc());
        vo.setOrderNo(orderNo);
        return vo;
    }

    private SeckillActivityVO toActivityVO(SeckillActivity activity, Product product) {
        SeckillActivityVO vo = new SeckillActivityVO();
        BeanUtils.copyProperties(activity, vo);
        if (product != null) {
            vo.setProductName(product.getName());
            vo.setOriginalPrice(product.getPrice());
        }
        String redisStock = stringRedisTemplate.opsForValue().get(SeckillRedisKeys.stockKey(activity.getId()));
        vo.setRedisStock(redisStock);
        vo.setPreheated(redisStock != null);
        return vo;
    }
}
