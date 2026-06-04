package com.flashmall.order.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.flashmall.common.api.Result;
import com.flashmall.common.auth.UserContext;
import com.flashmall.order.dto.CreateOrderRequest;
import com.flashmall.order.service.OrderService;
import com.flashmall.order.vo.OrderVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 普通订单接口 Controller。
 */
@RestController
@RequestMapping("/api/order")
@RequiredArgsConstructor
public class OrderController {
    /** 订单业务服务，负责普通下单、支付、取消、查询等核心逻辑。 */
    private final OrderService orderService;

    /**
     * 普通下单接口。
     *
     * 请求方式：POST /api/order
     * 作用：普通用户直接购买商品，会扣减 product.stock 并创建 order_info。
     */
    @PostMapping
    public Result<OrderVO> create(@Valid @RequestBody CreateOrderRequest request) {
        return Result.ok(orderService.createOrder(UserContext.getUserId(), request));
    }

    /**
     * 查询订单详情。
     *
     * 请求方式：GET /api/order/{orderNo}
     * orderNo 是路径变量，例如 /api/order/FM202606030001。
     */
    @GetMapping("/{orderNo}")
    public Result<OrderVO> detail(@PathVariable String orderNo) {
        return Result.ok(orderService.getOrder(UserContext.getUserId(), orderNo));
    }

    /**
     * 查询当前用户订单分页。
     *
     * 请求方式：GET /api/order/page?pageNo=1&pageSize=10
     * 作用：只查询当前登录用户自己的订单。
     */
    @GetMapping("/page")
    public Result<Page<OrderVO>> page(@RequestParam(defaultValue = "1") long pageNo,
                                      @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(orderService.pageOrders(UserContext.getUserId(), pageNo, pageSize));
    }

    /**
     * 模拟支付接口。
     *
     * 请求方式：POST /api/order/{orderNo}/pay
     * 作用：把待支付订单状态改为已支付。
     */
    @PostMapping("/{orderNo}/pay")
    public Result<OrderVO> pay(@PathVariable String orderNo) {
        return Result.ok(orderService.payOrder(UserContext.getUserId(), orderNo));
    }

    /**
     * 取消订单接口。
     *
     * 请求方式：POST /api/order/{orderNo}/cancel
     * 作用：取消待支付订单，并回补普通商品库存。
     */
    @PostMapping("/{orderNo}/cancel")
    public Result<OrderVO> cancel(@PathVariable String orderNo) {
        return Result.ok(orderService.cancelOrder(UserContext.getUserId(), orderNo));
    }
}
