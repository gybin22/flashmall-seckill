package com.flashmall.common.auth;

/**
 * 1. USER：普通用户，可以浏览商品、下普通订单、参与秒杀。
 * 2. ADMIN：管理员，可以创建商品、创建活动、预热库存、处理失败消息。
 */
public final class UserRole {
    /** 工具类不允许被 new。 */
    private UserRole() {
    }

    /** 普通用户角色。 */
    public static final String USER = "USER";

    /** 管理员角色。 */
    public static final String ADMIN = "ADMIN";
}
