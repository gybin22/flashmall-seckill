package com.flashmall.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 注册请求 DTO。DTO 是前端传给后端的请求参数对象。 */
@Data
public class RegisterRequest {
    /** 注册用户名，长度 3 到 32 位。 */
    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 32, message = "用户名长度必须在3到32位之间")
    private String username;

    /** 注册密码，长度 6 到 32 位，保存入库前会用 BCrypt 加密。 */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度必须在6到32位之间")
    private String password;

    /** 手机号，可为空；如果填写必须符合中国大陆手机号格式。 */
    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;
}
