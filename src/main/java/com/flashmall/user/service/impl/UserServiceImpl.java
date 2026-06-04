package com.flashmall.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.flashmall.common.auth.TokenStore;
import com.flashmall.common.auth.UserRole;
import com.flashmall.common.exception.BusinessException;
import com.flashmall.user.dto.LoginRequest;
import com.flashmall.user.dto.RegisterRequest;
import com.flashmall.user.entity.UserInfo;
import com.flashmall.user.mapper.UserMapper;
import com.flashmall.user.service.UserService;
import com.flashmall.user.vo.LoginResponse;
import com.flashmall.user.vo.UserInfoVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户业务实现类。
 *
 * 主要负责：注册、登录、查询当前用户信息。
 * 注册用户密码使用 BCrypt 加密；init.sql 中的测试账号支持 {noop} 明文前缀。
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    /** 用户表数据库访问对象。 */
    private final UserMapper userMapper;
    /** Token 存储组件，负责创建和查询登录 token。 */
    private final TokenStore tokenStore;
    /** BCrypt 密码加密器。 */
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /** 注册普通用户。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long register(RegisterRequest request) {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<UserInfo>()
                .eq(UserInfo::getUsername, request.getUsername()));
        if (count > 0) {
            throw BusinessException.of("用户名已存在");
        }

        UserInfo user = new UserInfo();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone());
        // 普通注册用户一律是 USER，不能通过注册接口创建管理员。
        user.setRole(UserRole.USER);
        user.setStatus(1);
        userMapper.insert(user);
        return user.getId();
    }

    /** 登录并返回 token。 */
    @Override
    public LoginResponse login(LoginRequest request) {
        UserInfo user = userMapper.selectOne(new LambdaQueryWrapper<UserInfo>()
                .eq(UserInfo::getUsername, request.getUsername())
                .last("LIMIT 1"));
        if (user == null || !matchesPassword(request.getPassword(), user.getPassword())) {
            throw BusinessException.of("用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw BusinessException.of("账号已被禁用");
        }
        String role = user.getRole() == null ? UserRole.USER : user.getRole();
        String token = tokenStore.createToken(user.getId(), role);
        return new LoginResponse(token, user.getId(), user.getUsername(), role);
    }

    /** 查询用户展示信息。 */
    @Override
    public UserInfoVO getUserInfo(Long userId) {
        UserInfo user = userMapper.selectById(userId);
        if (user == null) {
            throw BusinessException.of("用户不存在");
        }
        return new UserInfoVO(user.getId(), user.getUsername(), user.getPhone(), user.getRole());
    }

    /**
     * 校验密码。
     * rawPassword 是用户输入的明文密码；storedPassword 是数据库保存的密码。
     */
    private boolean matchesPassword(String rawPassword, String storedPassword) {
        if (storedPassword == null) {
            return false;
        }
        // init.sql 中的管理员账号使用 {noop}123456，方便本地快速测试；普通注册用户仍然使用 BCrypt。
        if (storedPassword.startsWith("{noop}")) {
            return rawPassword.equals(storedPassword.substring("{noop}".length()));
        }
        return passwordEncoder.matches(rawPassword, storedPassword);
    }
}
