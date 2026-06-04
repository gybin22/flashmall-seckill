package com.flashmall.common.config;

import com.flashmall.common.auth.AuthInterceptor;
import com.flashmall.common.auth.RoleInterceptor;
import com.flashmall.common.ratelimit.RateLimitInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;


@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {
    private final AuthInterceptor authInterceptor;
    private final RoleInterceptor roleInterceptor;
    private final RateLimitInterceptor rateLimitInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/user/info", "/api/order", "/api/order/**", "/api/seckill", "/api/seckill/**", "/api/admin/**")
                .order(0);

        // RoleInterceptor 必须放在 AuthInterceptor 后面，因为它依赖 UserContext 中的当前用户角色。
        registry.addInterceptor(roleInterceptor)
                .addPathPatterns("/api/**")
                .order(10);

        // 第五阶段新增：接口限流拦截器。只有标注 @RateLimit 的接口才会真正执行限流逻辑。
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/api/**")
                .order(20);
    }
}
