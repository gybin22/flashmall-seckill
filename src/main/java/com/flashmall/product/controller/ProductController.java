package com.flashmall.product.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.flashmall.common.api.Result;
import com.flashmall.common.auth.RequireRole;
import com.flashmall.common.auth.UserRole;
import com.flashmall.common.ratelimit.RateLimit;
import com.flashmall.common.ratelimit.RateLimitScope;
import com.flashmall.product.dto.ProductCreateRequest;
import com.flashmall.product.entity.Product;
import com.flashmall.product.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商品接口 Controller。
 */
@RestController
@RequiredArgsConstructor
public class ProductController {
    /** 商品业务服务，封装商品查询、缓存查询、创建商品等逻辑。 */
    private final ProductService productService;

    /**
     * 商品分页查询接口。
     *
     * 请求方式：GET /api/product/page?pageNo=1&pageSize=10&keyword=手机
     * 作用：给首页商品列表、后台商品列表使用。
     * 限流：按 IP 限流，避免匿名用户或压测流量打爆查询接口。
     */
    @RateLimit(key = "product-page", scope = RateLimitScope.IP, maxRequests = 200, windowSeconds = 10)
    @GetMapping("/api/product/page")
    public Result<Page<Product>> page(@RequestParam(defaultValue = "1") long pageNo,
                                      @RequestParam(defaultValue = "10") long pageSize,
                                      @RequestParam(required = false) String keyword) {
        return Result.ok(productService.pageProducts(pageNo, pageSize, keyword));
    }

    /**
     * 商品详情接口。
     *
     * 请求方式：GET /api/product/{productId}
     * productId 是路径变量，例如 /api/product/1。
     * 作用：查询单个商品详情。热点商品会优先走 Redis 缓存。
     */
    @RateLimit(key = "product-detail", scope = RateLimitScope.IP, maxRequests = 200, windowSeconds = 10)
    @GetMapping("/api/product/{productId}")
    public Result<Product> detail(@PathVariable Long productId) {
        return Result.ok(productService.getProduct(productId));
    }

    /**
     * 管理员创建商品接口。
     *
     * 请求方式：POST /api/admin/product
     * 权限：只有 ADMIN 可以访问。
     * 作用：创建普通商品，用于后续普通下单或创建秒杀活动。
     */
    @RequireRole(UserRole.ADMIN)
    @PostMapping("/api/admin/product")
    public Result<Long> create(@Valid @RequestBody ProductCreateRequest request) {
        return Result.ok(productService.createProduct(request));
    }
}
