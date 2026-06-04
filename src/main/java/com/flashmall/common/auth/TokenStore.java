package com.flashmall.common.auth;


public interface TokenStore {
    String createToken(Long userId, String role);
    LoginUser getLoginUser(String token);
    void removeToken(String token);
}
