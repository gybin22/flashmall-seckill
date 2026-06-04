package com.flashmall.seckill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flashmall.seckill.entity.SeckillActivity;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/** 秒杀活动 Mapper，负责访问 seckill_activity 表。 */
public interface SeckillActivityMapper extends BaseMapper<SeckillActivity> {
    /**
     * 条件扣减数据库秒杀库存。
     * Redis Lua 是前置扣减，MySQL 条件更新是最终兜底，保证数据库库存不会扣成负数。
     */
    @Update("UPDATE seckill_activity SET available_stock = available_stock - 1, update_time = NOW() " +
            "WHERE id = #{activityId} AND status = 1 AND available_stock > 0")
    int decreaseAvailableStock(@Param("activityId") Long activityId);

    /** 回补数据库秒杀库存，例如 MQ 发送失败或消费者创建订单失败时使用。 */
    @Update("UPDATE seckill_activity SET available_stock = available_stock + 1, update_time = NOW() WHERE id = #{activityId}")
    int increaseAvailableStock(@Param("activityId") Long activityId);

    /** 禁用活动，例如管理员取消秒杀活动。 */
    @Update("UPDATE seckill_activity SET status = 0, update_time = NOW() WHERE id = #{activityId} AND status = 1")
    int disableActivity(@Param("activityId") Long activityId);
}
