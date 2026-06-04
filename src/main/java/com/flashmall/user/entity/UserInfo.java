package com.flashmall.user.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 用户实体类，对应数据库 user_info 表。保存登录账号、密码、角色等基础信息。 */
@Data
@TableName("user_info")
public class UserInfo {
    /** 用户主键 ID，数据库自增生成。 */
    @TableId
    private Long id;

    /** 登录用户名，系统内唯一。 */
    private String username;

    /** 登录密码。注册用户保存 BCrypt 密文；初始化账号可用 {noop} 明文前缀方便本地测试。 */
    private String password;

    /** 用户手机号，可为空，主要用于展示或扩展短信登录。 */
    private String phone;

    /** 用户角色。USER 表示普通用户；ADMIN 表示管理员。 */
    private String role;

    /** 用户状态。1 表示正常；0 表示禁用。 */
    private Integer status;

    /** 创建时间，由数据库默认填充。 */
    private LocalDateTime createTime;

    /** 更新时间，记录最近一次修改时间。 */
    private LocalDateTime updateTime;
}
