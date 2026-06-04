package com.flashmall.common.ratelimit;

import java.lang.annotation.*;


@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {

    /**
     * 限流业务名。
     * 建议使用稳定名称，例如 seckill、product-detail、order-query。
     */
    String key();

    /**
     * 限流维度。
     */
    RateLimitScope scope() default RateLimitScope.USER;

    /**
     * 时间窗口内允许的最大请求数。
     */
    int maxRequests() default 1;

    /**
     * 时间窗口秒数。
     */
    int windowSeconds() default 1;
}
