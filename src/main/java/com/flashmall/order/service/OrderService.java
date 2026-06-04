package com.flashmall.order.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.flashmall.order.dto.CreateOrderRequest;
import com.flashmall.order.vo.OrderVO;

/**
 * 订单业务接口。
 */
public interface OrderService {
    /** 普通下单：扣减普通商品库存并创建 order_info。 */
    OrderVO createOrder(Long userId, CreateOrderRequest request);

    /** 查询当前用户的某个订单详情。 */
    OrderVO getOrder(Long userId, String orderNo);

    /** 分页查询当前用户的订单列表。 */
    Page<OrderVO> pageOrders(Long userId, long pageNo, long pageSize);

    /** 模拟支付订单：待支付 -> 已支付。 */
    OrderVO payOrder(Long userId, String orderNo);

    /** 取消待支付订单，并回补普通库存。 */
    OrderVO cancelOrder(Long userId, String orderNo);
}
