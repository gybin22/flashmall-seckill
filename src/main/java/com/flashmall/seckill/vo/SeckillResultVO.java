package com.flashmall.seckill.vo;

import lombok.Data;

/** 秒杀结果查询 VO。前端轮询该对象判断最终成功或失败。 */
@Data
public class SeckillResultVO {
    /** 秒杀活动 ID。 */
    private Long activityId;
    /** 当前查询用户 ID。 */
    private Long userId;
    /** 秒杀结果状态编码。 */
    private Integer status;
    /** 秒杀结果提示文案。 */
    private String message;
    /** 成功时返回订单号。 */
    private String orderNo;
}
