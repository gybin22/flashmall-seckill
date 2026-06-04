package com.flashmall.failedmessage.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.flashmall.common.api.Result;
import com.flashmall.common.auth.RequireRole;
import com.flashmall.common.auth.UserRole;
import com.flashmall.failedmessage.service.FailedMessageService;
import com.flashmall.failedmessage.vo.FailedMessageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 失败消息后台 Controller。
 *
 * 作用：给管理员查看死信消息、人工重试、标记人工处理。
 * 这些接口必须限制 ADMIN 访问，普通用户不应该看到系统内部失败消息。
 */
@RestController
@RequestMapping("/api/admin/failed-messages")
@RequiredArgsConstructor
@RequireRole(UserRole.ADMIN)
public class FailedMessageAdminController {
    /** 失败消息服务，负责分页查询、人工重试、状态流转。 */
    private final FailedMessageService failedMessageService;

    /**
     * 分页查询失败消息。
     *
     * 请求方式：GET /api/admin/failed-messages?pageNo=1&pageSize=10&status=0
     * status 可选：0 等待重试，1 重试中，2 成功，3 失败，4 需人工处理。
     */
    @GetMapping
    public Result<Page<FailedMessageVO>> page(@RequestParam(defaultValue = "1") long pageNo,
                                              @RequestParam(defaultValue = "10") long pageSize,
                                              @RequestParam(required = false) Integer status) {
        return Result.ok(failedMessageService.pageMessages(pageNo, pageSize, status));
    }

    /**
     * 人工重试失败消息。
     *
     * 请求方式：POST /api/admin/failed-messages/{id}/retry
     * 作用：把 failed_message 中保存的 payload 重新投递到 RabbitMQ 主交换机。
     */
    @PostMapping("/{id}/retry")
    public Result<Void> retry(@PathVariable Long id) {
        failedMessageService.manualRetry(id);
        return Result.ok(null);
    }

    /**
     * 标记失败消息需要人工处理。
     *
     * 请求方式：POST /api/admin/failed-messages/{id}/manual-required?reason=xxx
     * 作用：当重试多次仍失败时，把消息标记为 MANUAL_REQUIRED，避免无限重试。
     */
    @PostMapping("/{id}/manual-required")
    public Result<Void> manualRequired(@PathVariable Long id,
                                       @RequestParam(defaultValue = "管理员标记人工处理") String reason) {
        failedMessageService.markManualRequired(id, reason);
        return Result.ok(null);
    }
}
