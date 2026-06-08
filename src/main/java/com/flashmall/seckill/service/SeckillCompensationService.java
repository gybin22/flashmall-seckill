package com.flashmall.seckill.service;

/**
 * 秒杀补偿服务。
 *
 * 主要解决：Redis Lua 已经预扣库存，但后续订单没有创建成功时，
 * 需要把 Redis 库存和用户秒杀标记恢复，避免库存被“占住”。
 */
public interface SeckillCompensationService {

    /**
     * 对 Redis 预扣库存做一次幂等补偿。
     *
     * @param messageId  MQ 消息唯一 ID，用作补偿幂等 key
     * @param activityId 秒杀活动 ID
     * @param userId     用户 ID
     * @param reason     补偿原因，便于日志排查
     * @return true 表示本次实际执行了回补；false 表示跳过回补，例如订单已存在或已经补偿过
     */
    boolean compensateRedisOnce(String messageId, Long activityId, Long userId, String reason);
}
