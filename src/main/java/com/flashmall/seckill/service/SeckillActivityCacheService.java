package com.flashmall.seckill.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flashmall.seckill.constant.SeckillRedisKeys;
import com.flashmall.seckill.entity.SeckillActivity;
import com.flashmall.seckill.mapper.SeckillActivityMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 秒杀活动实体缓存服务。

 */
@Service
public class SeckillActivityCacheService {

    private static final String NULL_VALUE = "NULL";
    private static final Duration ACTIVITY_TTL = Duration.ofMinutes(30);
    private static final Duration NULL_TTL = Duration.ofMinutes(2);

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final SeckillActivityMapper activityMapper;

    public SeckillActivityCacheService(StringRedisTemplate stringRedisTemplate,
                                       ObjectMapper objectMapper,
                                       SeckillActivityMapper activityMapper) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
        this.activityMapper = activityMapper;
    }

    public SeckillActivity getActivityById(Long activityId) {
        String key = SeckillRedisKeys.activityEntityKey(activityId);
        String cached = stringRedisTemplate.opsForValue().get(key);

        if (NULL_VALUE.equals(cached)) {
            return null;
        }

        if (cached != null && !cached.isBlank()) {
            try {
                return objectMapper.readValue(cached, SeckillActivity.class);
            } catch (Exception e) {
                // 如果缓存内容损坏，删除脏数据并回源数据库，避免一直读到错误缓存。
                stringRedisTemplate.delete(key);
            }
        }

        SeckillActivity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            stringRedisTemplate.opsForValue().set(key, NULL_VALUE, NULL_TTL);
            return null;
        }

        cacheActivity(activity, ACTIVITY_TTL);
        return activity;
    }

    /** 主动写入活动实体缓存，创建活动或预热时调用。 */
    public void cacheActivity(SeckillActivity activity, Duration ttl) {
        if (activity == null || activity.getId() == null) {
            return;
        }
        try {
            stringRedisTemplate.opsForValue().set(
                    SeckillRedisKeys.activityEntityKey(activity.getId()),
                    objectMapper.writeValueAsString(activity),
                    ttl == null ? ACTIVITY_TTL : ttl
            );
        } catch (Exception ignored) {
            // 缓存失败不能影响主交易链路。
        }
    }

    public void evictActivity(Long activityId) {
        stringRedisTemplate.delete(SeckillRedisKeys.activityEntityKey(activityId));
    }
}
