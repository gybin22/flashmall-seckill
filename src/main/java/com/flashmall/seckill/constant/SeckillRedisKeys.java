package com.flashmall.seckill.constant;

/**
 * 秒杀相关 Redis Key 统一生成工具类。
 *
 * 为什么要集中管理 key：
 * 1. 避免在代码各处手写字符串导致拼写不一致。
 * 2. 方便排查 Redis 时知道每类 key 的含义。
 * 3. 后续如果要改 key 前缀，只需要改这里。
 */
public final class SeckillRedisKeys {
    /** 工具类不允许被 new。 */
    private SeckillRedisKeys() {
    }

    /** Redis 中的秒杀库存 key，例如 seckill:stock:1。 */
    public static String stockKey(Long activityId) {
        return "seckill:stock:" + activityId;
    }

    /** 用户是否已经通过 Redis 秒杀资格校验的标记，例如 seckill:user:1:10001。 */
    public static String userKey(Long activityId, Long userId) {
        return "seckill:user:" + activityId + ":" + userId;
    }

    /** 秒杀结果查询 key：排队中、成功、失败等状态都写到这里。 */
    public static String resultKey(Long activityId, Long userId) {
        return "seckill:result:" + activityId + ":" + userId;
    }

    /** 秒杀活动展示缓存，保存 SeckillActivityVO JSON，主要给活动详情展示使用。 */
    public static String activityKey(Long activityId) {
        return "seckill:activity:" + activityId;
    }

    /**
     * 秒杀活动实体缓存，保存 SeckillActivity JSON。
     * 不能和 activityKey 共用同一个 key，否则 VO JSON 反序列化成 Entity 时会出现字段不匹配或脏缓存问题。
     */
    public static String activityEntityKey(Long activityId) {
        return "seckill:activity:entity:" + activityId;
    }

    /** MQ 消息消费幂等 key，例如 seckill:msg:{messageId}。 */
    public static String messageKey(String messageId) {
        return "seckill:msg:" + messageId;
    }

    /**
     * Redis 预扣库存补偿幂等 key，例如 seckill:compensate:{messageId}。
     *
     * 同一条秒杀 MQ 消息可能在消费者失败时补偿，也可能在死信队列扫描时补偿。
     * 这个 key 用来保证“同一条 messageId 对应的 Redis 库存最多只回补一次”，
     * 防止库存被重复加回导致后续超卖。
     */
    public static String compensateKey(String messageId) {
        return "seckill:compensate:" + messageId;
    }
}
