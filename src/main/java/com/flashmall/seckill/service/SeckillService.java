package com.flashmall.seckill.service;

import com.flashmall.seckill.dto.CreateSeckillActivityRequest;
import com.flashmall.seckill.vo.SeckillActivityVO;
import com.flashmall.seckill.vo.SeckillResponse;
import com.flashmall.seckill.vo.SeckillResultVO;

/** 秒杀业务接口：定义活动管理、库存预热、秒杀下单、结果查询等能力。 */
public interface SeckillService {
    /** 管理员创建活动，并从普通库存冻结 totalStock 到秒杀库存。 */
    SeckillActivityVO createActivity(CreateSeckillActivityRequest request);

    /** 查询秒杀活动详情。 */
    SeckillActivityVO getActivity(Long activityId);

    /** 管理员预热活动库存到 Redis。 */
    SeckillActivityVO preheatActivity(Long activityId);

    /** 管理员取消活动，并释放未售出的秒杀库存回普通库存。 */
    SeckillActivityVO cancelActivity(Long activityId);

    /** 用户参与秒杀：Redis Lua 预扣库存，成功后发送 MQ，接口快速返回排队中。 */
    SeckillResponse seckill(Long userId, Long activityId);

    /** 查询当前用户某场活动的秒杀结果。 */
    SeckillResultVO getResult(Long userId, Long activityId);
}
