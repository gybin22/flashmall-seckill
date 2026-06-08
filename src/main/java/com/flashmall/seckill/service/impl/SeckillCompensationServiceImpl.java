package com.flashmall.seckill.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flashmall.seckill.constant.SeckillRedisKeys;
import com.flashmall.seckill.constant.SeckillResultStatus;
import com.flashmall.seckill.entity.SeckillOrder;
import com.flashmall.seckill.mapper.SeckillOrderMapper;
import com.flashmall.seckill.service.SeckillCompensationService;
import com.flashmall.seckill.vo.SeckillResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 秒杀补偿服务实现。
 *
 * 为什么要单独抽出来：
 * 1. MQ 消费者业务失败时可能需要回补 Redis。
 * 2. 死信队列扫描落库时也可能需要回补 Redis。
 * 3. 如果两个地方各自 increment 库存，会出现重复回补。
 *
 * 所以这里使用 seckill:compensate:{messageId} 作为统一幂等标记，
 * 保证同一条 MQ 消息无论经过多少异常路径，Redis 库存最多只回补一次。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillCompensationServiceImpl implements SeckillCompensationService {
    /** 补偿幂等 key 保留 1 天，覆盖大部分 MQ 重投、死信扫描、人工排查窗口。 */
    private static final Duration COMPENSATE_EXPIRE = Duration.ofDays(1);

    /** 秒杀结果缓存保留 1 天，方便前端查询最终失败状态。 */
    private static final Duration RESULT_EXPIRE = Duration.ofDays(1);

    private final SeckillOrderMapper seckillOrderMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public boolean compensateRedisOnce(String messageId, Long activityId, Long userId, String reason) {
        if (messageId == null || messageId.isBlank() || activityId == null || userId == null) {
            log.warn("Redis 补偿参数不完整，跳过补偿，messageId={}, activityId={}, userId={}, reason={}",
                    messageId, activityId, userId, reason);
            return false;
        }

        // 1. 先查数据库是否已经创建过秒杀订单。
        //    如果订单已经存在，说明业务实际成功，不能再把 Redis 库存加回去。
        SeckillOrder existingOrder = seckillOrderMapper.selectOne(
                new LambdaQueryWrapper<SeckillOrder>()
                        .eq(SeckillOrder::getActivityId, activityId)
                        .eq(SeckillOrder::getUserId, userId)
                        .last("LIMIT 1")
        );
        if (existingOrder != null) {
            log.info("订单已存在，不进行 Redis 补偿，messageId={}, userId={}, activityId={}, orderNo={}",
                    messageId, userId, activityId, existingOrder.getOrderNo());
            return false;
        }

        // 2. 使用 messageId 做统一补偿幂等。
        //    消费者失败时补偿和死信扫描补偿都会抢同一个 key，只有第一次能成功。
        Boolean firstCompensate = stringRedisTemplate.opsForValue()
                .setIfAbsent(SeckillRedisKeys.compensateKey(messageId), "1", COMPENSATE_EXPIRE);
        if (Boolean.FALSE.equals(firstCompensate)) {
            log.info("该消息已经做过 Redis 补偿，跳过重复补偿，messageId={}, userId={}, activityId={}",
                    messageId, userId, activityId);
            saveFailedResult(userId, activityId, "秒杀失败，Redis 补偿已执行");
            return false;
        }

        // 3. 回补 Redis 秒杀库存。
        stringRedisTemplate.opsForValue().increment(SeckillRedisKeys.stockKey(activityId));

        // 4. 删除用户秒杀标记。
        //    这样用户不会因为一次失败消息永久占住“已参与”资格。
        stringRedisTemplate.delete(SeckillRedisKeys.userKey(activityId, userId));

        // 5. 更新秒杀结果，避免前端一直看到“排队中”。
        saveFailedResult(userId, activityId, "秒杀失败，已回补 Redis 库存");

        log.warn("Redis 预扣库存已补偿，messageId={}, userId={}, activityId={}, reason={}",
                messageId, userId, activityId, reason);
        return true;
    }

    private void saveFailedResult(Long userId, Long activityId, String message) {
        SeckillResultVO vo = new SeckillResultVO();
        vo.setUserId(userId);
        vo.setActivityId(activityId);
        vo.setStatus(SeckillResultStatus.FAIL.getCode());
        vo.setMessage(message);
        vo.setOrderNo(null);

        try {
            stringRedisTemplate.opsForValue().set(
                    SeckillRedisKeys.resultKey(activityId, userId),
                    objectMapper.writeValueAsString(vo),
                    RESULT_EXPIRE
            );
        } catch (Exception e) {
            // 结果缓存失败不能影响补偿主流程，否则可能导致库存已回补但异常继续扩散。
            log.warn("写入秒杀失败结果失败，userId={}, activityId={}", userId, activityId, e);
        }
    }
}
