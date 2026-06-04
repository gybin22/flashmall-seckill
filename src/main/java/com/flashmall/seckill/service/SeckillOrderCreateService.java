package com.flashmall.seckill.service;

import com.flashmall.seckill.mq.SeckillOrderMessage;



public interface SeckillOrderCreateService {
    void createOrderFromMessage(SeckillOrderMessage message);
}
