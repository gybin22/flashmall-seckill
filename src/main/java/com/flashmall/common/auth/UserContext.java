package com.flashmall.common.auth;

/**
 * 当前请求用户上下文。
 */
public class UserContext {
    /** 当前线程保存的登录用户信息。 */
    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    /** 写入当前请求用户信息，通常由 AuthInterceptor 调用。 */
    public static void set(LoginUser loginUser) {
        HOLDER.set(loginUser);
    }

    /** 获取当前请求完整登录用户对象。 */
    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 获取当前登录用户 ID。 */
    public static Long getUserId() {
        LoginUser loginUser = HOLDER.get();
        return loginUser == null ? null : loginUser.getUserId();
    }

    /** 获取当前登录用户角色。 */
    public static String getRole() {
        LoginUser loginUser = HOLDER.get();
        return loginUser == null ? null : loginUser.getRole();
    }

    /** 判断当前用户是否是管理员。 */
    public static boolean isAdmin() {
        return UserRole.ADMIN.equals(getRole());
    }

    public static void clear() {
        HOLDER.remove();
    }
}
