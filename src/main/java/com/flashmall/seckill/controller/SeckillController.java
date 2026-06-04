package com.flashmall.seckill.controller;

import com.flashmall.common.api.Result;
import com.flashmall.common.auth.RequireRole;
import com.flashmall.common.auth.UserContext;
import com.flashmall.common.auth.UserRole;
import com.flashmall.common.ratelimit.RateLimit;
import com.flashmall.common.ratelimit.RateLimitScope;
import com.flashmall.seckill.dto.CreateSeckillActivityRequest;
import com.flashmall.seckill.service.SeckillService;
import com.flashmall.seckill.vo.SeckillActivityVO;
import com.flashmall.seckill.vo.SeckillResponse;
import com.flashmall.seckill.vo.SeckillResultVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 秒杀接口。
 */
@RestController
@RequiredArgsConstructor
public class SeckillController {
    private final SeckillService seckillService;

    /** 管理员创建秒杀活动：会从 product.stock 冻结 totalStock 到秒杀库存。 */
    @RequireRole(UserRole.ADMIN)
    @PostMapping("/api/admin/seckill/activity")
    public Result<SeckillActivityVO> createActivity(@Valid @RequestBody CreateSeckillActivityRequest request) {
        return Result.ok(seckillService.createActivity(request));
    }

    /** 管理员预热活动库存到 Redis。 */
    @RequireRole(UserRole.ADMIN)
    @PostMapping("/api/admin/seckill/activity/{activityId}/preheat")
    public Result<SeckillActivityVO> preheat(@PathVariable Long activityId) {
        return Result.ok(seckillService.preheatActivity(activityId));
    }

    /** 管理员取消活动：释放未售出的 available_stock 回普通库存。 */
    @RequireRole(UserRole.ADMIN)
    @PostMapping("/api/admin/seckill/activity/{activityId}/cancel")
    public Result<SeckillActivityVO> cancel(@PathVariable Long activityId) {
        return Result.ok(seckillService.cancelActivity(activityId));
    }

    /** 普通用户和管理员都可以查看活动详情。 */
    @RateLimit(key = "seckill-activity", scope = RateLimitScope.IP, maxRequests = 100, windowSeconds = 10)
    @GetMapping("/api/seckill/activity/{activityId}")
    public Result<SeckillActivityVO> getActivity(@PathVariable Long activityId) {
        return Result.ok(seckillService.getActivity(activityId));
    }

    /** 普通用户参与秒杀。每个用户 1 秒最多请求 1 次，降低重复点击和恶意刷接口压力。 */
    @RateLimit(key = "seckill", scope = RateLimitScope.USER, maxRequests = 1, windowSeconds = 1)
    @PostMapping("/api/seckill/{activityId}")
    public Result<SeckillResponse> seckill(@PathVariable Long activityId) {
        return Result.ok(seckillService.seckill(UserContext.getUserId(), activityId));
    }

    /** 查询当前用户的秒杀结果。允许适度轮询，但限制过高频率。 */
    @RateLimit(key = "seckill-result", scope = RateLimitScope.USER, maxRequests = 5, windowSeconds = 1)
    @GetMapping("/api/seckill/result/{activityId}")
    public Result<SeckillResultVO> result(@PathVariable Long activityId) {
        return Result.ok(seckillService.getResult(UserContext.getUserId(), activityId));
    }
}
