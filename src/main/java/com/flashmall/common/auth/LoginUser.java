package com.flashmall.common.auth;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前登录用户信息。
 * 该对象保存在 UserContext 的 ThreadLocal 中，只在一次请求内有效。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {
    /** 当前登录用户 ID。 */
    private Long userId;
    /** 当前登录用户角色。 */
    private String role;
}
