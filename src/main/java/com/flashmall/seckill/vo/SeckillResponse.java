package com.flashmall.seckill.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 秒杀接口响应 VO。异步秒杀通常先返回“排队中”。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillResponse {
    /** 秒杀请求受理状态。0 常表示排队中，其他值表示失败原因。 */
    private Integer status;
    /** 返回给前端的提示文案。 */
    private String message;
    /** 秒杀成功后的订单号；排队中或失败时通常为空。 */
    private String orderNo;
}
