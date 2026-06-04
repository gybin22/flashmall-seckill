package com.flashmall.user.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/** 用户信息展示 VO。 */
@Data
@AllArgsConstructor
public class UserInfoVO {
    /** 用户 ID。 */
    private Long userId;
    /** 用户名。 */
    private String username;
    /** 手机号。 */
    private String phone;
    /** 用户角色。 */
    private String role;
}
