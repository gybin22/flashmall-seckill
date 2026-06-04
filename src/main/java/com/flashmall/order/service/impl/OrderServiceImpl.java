package com.flashmall.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.flashmall.common.exception.BusinessException;
import com.flashmall.order.constant.OrderSourceType;
import com.flashmall.order.constant.OrderStatus;
import com.flashmall.order.dto.CreateOrderRequest;
import com.flashmall.order.entity.OrderInfo;
import com.flashmall.order.mapper.OrderMapper;
import com.flashmall.order.service.OrderService;
import com.flashmall.order.vo.OrderVO;
import com.flashmall.product.entity.Product;
import com.flashmall.product.mapper.ProductMapper;
import com.flashmall.product.service.ProductCacheService;
import com.flashmall.seckill.constant.SeckillRedisKeys;
import com.flashmall.seckill.mapper.SeckillActivityMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 普通订单服务。
 */
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {
    private static final DateTimeFormatter ORDER_NO_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final OrderMapper orderMapper;
    private final ProductMapper productMapper;
    private final ProductCacheService productCacheService;
    private final SeckillActivityMapper seckillActivityMapper;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO createOrder(Long userId, CreateOrderRequest request) {
        Product product = productMapper.selectById(request.getProductId());
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw BusinessException.of("商品不存在或已下架");
        }
        int updated = productMapper.decreaseStock(product.getId(), request.getQuantity());
        if (updated == 0) {
            throw BusinessException.of("库存不足");
        }
        // 普通库存被扣减后，商品详情缓存中的 stock 已经过期，需要删除。
        productCacheService.evictProduct(product.getId());

        OrderInfo order = new OrderInfo();
        order.setOrderNo(generateOrderNo());
        order.setUserId(userId);
        order.setProductId(product.getId());
        order.setProductName(product.getName());
        order.setQuantity(request.getQuantity());
        order.setPayAmount(product.getPrice().multiply(BigDecimal.valueOf(request.getQuantity())));
        order.setOrderStatus(OrderStatus.WAIT_PAY.getCode());
        order.setSourceType(OrderSourceType.NORMAL);
        orderMapper.insert(order);
        return toVO(order);
    }

    @Override
    public OrderVO getOrder(Long userId, String orderNo) {
        OrderInfo order = selectUserOrder(userId, orderNo);
        return toVO(order);
    }

    @Override
    public Page<OrderVO> pageOrders(Long userId, long pageNo, long pageSize) {
        Page<OrderInfo> page = orderMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<OrderInfo>()
                        .eq(OrderInfo::getUserId, userId)
                        .orderByDesc(OrderInfo::getCreateTime));
        Page<OrderVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        voPage.setRecords(page.getRecords().stream().map(this::toVO).toList());
        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO payOrder(Long userId, String orderNo) {
        OrderInfo order = selectUserOrder(userId, orderNo);
        if (order.getOrderStatus() != OrderStatus.WAIT_PAY.getCode()) {
            throw BusinessException.of("只有待支付订单可以支付");
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = orderMapper.update(null, new LambdaUpdateWrapper<OrderInfo>()
                .eq(OrderInfo::getId, order.getId())
                .eq(OrderInfo::getOrderStatus, OrderStatus.WAIT_PAY.getCode())
                .set(OrderInfo::getOrderStatus, OrderStatus.PAID.getCode())
                .set(OrderInfo::getPayTime, now));
        if (updated == 0) {
            throw BusinessException.of("订单状态已变化，请刷新后重试");
        }
        order.setOrderStatus(OrderStatus.PAID.getCode());
        order.setPayTime(now);
        return toVO(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO cancelOrder(Long userId, String orderNo) {
        OrderInfo order = selectUserOrder(userId, orderNo);
        if (order.getOrderStatus() != OrderStatus.WAIT_PAY.getCode()) {
            throw BusinessException.of("只有待支付订单可以取消");
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = orderMapper.update(null, new LambdaUpdateWrapper<OrderInfo>()
                .eq(OrderInfo::getId, order.getId())
                .eq(OrderInfo::getOrderStatus, OrderStatus.WAIT_PAY.getCode())
                .set(OrderInfo::getOrderStatus, OrderStatus.CANCELED.getCode())
                .set(OrderInfo::getCloseTime, now));
        if (updated == 0) {
            throw BusinessException.of("订单状态已变化，请刷新后重试");
        }
        if (order.getSourceType() != null && order.getSourceType() == OrderSourceType.SECKILL && order.getActivityId() != null) {
            // 秒杀订单取消后回补的是秒杀活动库存，不直接回补普通库存。
            seckillActivityMapper.increaseAvailableStock(order.getActivityId());
            String stockKey = SeckillRedisKeys.stockKey(order.getActivityId());
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(stockKey))) {
                stringRedisTemplate.opsForValue().increment(stockKey, order.getQuantity());
            }
        } else {
            // 普通订单取消后回补 product.stock，并删除商品详情缓存。
            productMapper.increaseStock(order.getProductId(), order.getQuantity());
            productCacheService.evictProduct(order.getProductId());
        }
        order.setOrderStatus(OrderStatus.CANCELED.getCode());
        order.setCloseTime(now);
        return toVO(order);
    }

    private OrderInfo selectUserOrder(Long userId, String orderNo) {
        OrderInfo order = orderMapper.selectOne(new LambdaQueryWrapper<OrderInfo>()
                .eq(OrderInfo::getUserId, userId)
                .eq(OrderInfo::getOrderNo, orderNo)
                .last("LIMIT 1"));
        if (order == null) {
            throw BusinessException.of("订单不存在");
        }
        return order;
    }

    private String generateOrderNo() {
        int random = ThreadLocalRandom.current().nextInt(100000, 1000000);
        return "ORD" + LocalDateTime.now().format(ORDER_NO_TIME_FORMATTER) + random;
    }

    private OrderVO toVO(OrderInfo order) {
        OrderVO vo = new OrderVO();
        BeanUtils.copyProperties(order, vo);
        vo.setOrderStatusDesc(switch (order.getOrderStatus()) {
            case 0 -> OrderStatus.WAIT_PAY.getDesc();
            case 1 -> OrderStatus.PAID.getDesc();
            case 2 -> OrderStatus.CANCELED.getDesc();
            default -> "未知状态";
        });
        return vo;
    }
}
