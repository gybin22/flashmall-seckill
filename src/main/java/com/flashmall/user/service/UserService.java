package com.flashmall.user.service;

import com.flashmall.user.dto.LoginRequest;
import com.flashmall.user.dto.RegisterRequest;
import com.flashmall.user.vo.LoginResponse;
import com.flashmall.user.vo.UserInfoVO;

/** 用户业务接口：定义用户模块对外提供的能力。 */
public interface UserService {
    /** 注册普通用户，返回新用户 ID。 */
    Long register(RegisterRequest request);

    /** 用户登录，成功后返回 token 和用户基础信息。 */
    LoginResponse login(LoginRequest request);

    /** 根据用户 ID 查询用户信息，一般用于 /api/user/info。 */
    UserInfoVO getUserInfo(Long userId);
}
