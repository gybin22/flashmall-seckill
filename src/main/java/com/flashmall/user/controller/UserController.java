package com.flashmall.user.controller;

import com.flashmall.common.api.Result;
import com.flashmall.common.auth.UserContext;
import com.flashmall.user.dto.LoginRequest;
import com.flashmall.user.dto.RegisterRequest;
import com.flashmall.user.service.UserService;
import com.flashmall.user.vo.LoginResponse;
import com.flashmall.user.vo.UserInfoVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户接口 Controller。
 */
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {
    /** 用户业务服务，真正的注册、登录、查询逻辑都在 UserServiceImpl 中。 */
    private final UserService userService;

    /**
     * 注册接口。
     *
     * 请求方式：POST /api/user/register
     * 请求体：RegisterRequest，例如 {"username":"alice","password":"123456","phone":"13800138000"}
     * 作用：创建一个普通用户 USER。
     */
    @PostMapping("/register")
    public Result<Long> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok(userService.register(request));
    }

    /**
     * 登录接口。
     *
     * 请求方式：POST /api/user/login
     * 作用：校验用户名和密码，成功后返回 token。
     * 后续需要登录的接口都要带请求头 Authorization: Bearer {token}。
     */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(userService.login(request));
    }

    /**
     * 当前用户信息接口。
     *
     * 请求方式：GET /api/user/info
     * 作用：根据 token 中识别出的 userId 查询当前登录用户信息。
     * UserContext.getUserId() 的值由 AuthInterceptor 提前写入。
     */
    @GetMapping("/info")
    public Result<UserInfoVO> info() {
        return Result.ok(userService.getUserInfo(UserContext.getUserId()));
    }
}
