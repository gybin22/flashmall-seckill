package com.flashmall.user.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/** 登录响应 VO，返回 token 和用户基础信息。 */
@Data
@AllArgsConstructor
public class LoginResponse {
    /** 登录成功后返回的访问令牌。后续请求放入 Authorization: Bearer token。 */
    private String token;
    /** 当前登录用户 ID。 */
    private Long userId;
    /** 当前登录用户名。 */
    private String username;
    /** 当前登录用户角色。 */
    private String role;
}
