package com.flashmall.user.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 登录请求 DTO。 */
@Data
public class LoginRequest {
    /** 登录用户名。 */
    @NotBlank(message = "用户名不能为空")
    private String username;

    /** 登录密码，后端会和数据库密码进行校验。 */
    @NotBlank(message = "密码不能为空")
    private String password;
}
