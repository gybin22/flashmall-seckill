-- FlashMall 数据库初始化脚本。


SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

CREATE DATABASE IF NOT EXISTS flashmall DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE flashmall;

DROP TABLE IF EXISTS failed_message;
DROP TABLE IF EXISTS seckill_order;
DROP TABLE IF EXISTS order_info;
DROP TABLE IF EXISTS seckill_activity;
DROP TABLE IF EXISTS product;
DROP TABLE IF EXISTS user_info;

CREATE TABLE user_info (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '用户ID',
    username VARCHAR(64) NOT NULL COMMENT '用户名',
    password VARCHAR(128) NOT NULL COMMENT '密码',
    phone VARCHAR(32) DEFAULT NULL COMMENT '手机号',
    role VARCHAR(20) NOT NULL DEFAULT 'USER' COMMENT '角色：USER普通用户，ADMIN管理员',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1正常，0禁用',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_username (username),
    KEY idx_phone (phone),
    KEY idx_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

CREATE TABLE product (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '商品ID',
    name VARCHAR(128) NOT NULL COMMENT '商品名称',
    description VARCHAR(512) DEFAULT NULL COMMENT '商品描述',
    price DECIMAL(10, 2) NOT NULL COMMENT '商品价格',
    stock INT NOT NULL COMMENT '普通可售库存数量',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1上架，0下架',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_status (status),
    KEY idx_name (name),
    KEY idx_status_create_time (status, create_time) COMMENT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='商品表';

CREATE TABLE seckill_activity (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '秒杀活动ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    seckill_price DECIMAL(10, 2) NOT NULL COMMENT '秒杀价',
    total_stock INT NOT NULL COMMENT '活动总库存',
    available_stock INT NOT NULL COMMENT '数据库剩余活动库存',
    start_time DATETIME NOT NULL COMMENT '开始时间',
    end_time DATETIME NOT NULL COMMENT '结束时间',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1启用，0取消/禁用',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_product_id (product_id),
    KEY idx_status_time (status, start_time, end_time),
    KEY idx_product_status (product_id, status) COMMENT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='秒杀活动表';

CREATE TABLE order_info (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '订单ID',
    order_no VARCHAR(64) NOT NULL COMMENT '订单号',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    activity_id BIGINT DEFAULT NULL COMMENT '秒杀活动ID，普通订单为空',
    product_name VARCHAR(128) NOT NULL COMMENT '下单时商品名称快照',
    quantity INT NOT NULL COMMENT '购买数量',
    pay_amount DECIMAL(10, 2) NOT NULL COMMENT '支付金额',
    order_status TINYINT NOT NULL COMMENT '订单状态：0待支付，1已支付，2已取消',
    source_type TINYINT NOT NULL DEFAULT 0 COMMENT '订单来源：0普通订单，1秒杀订单',
    pay_time DATETIME DEFAULT NULL COMMENT '支付时间',
    close_time DATETIME DEFAULT NULL COMMENT '关闭时间',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_user_id (user_id),
    KEY idx_product_id (product_id),
    KEY idx_activity_id (activity_id),
    KEY idx_user_status_time (user_id, order_status, create_time),
    KEY idx_user_create_time (user_id, create_time) COMMENT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='订单表';

CREATE TABLE seckill_order (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '秒杀订单ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    activity_id BIGINT NOT NULL COMMENT '活动ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    order_id BIGINT NOT NULL COMMENT '订单ID',
    order_no VARCHAR(64) NOT NULL COMMENT '订单号',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_activity (user_id, activity_id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_activity_id (activity_id),
    KEY idx_activity_time (activity_id, create_time) COMMENT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='秒杀订单表';

CREATE TABLE failed_message (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '失败消息ID',
    message_id VARCHAR(128) NOT NULL COMMENT '业务消息ID',
    message_type VARCHAR(64) NOT NULL COMMENT '消息类型',
    source_exchange VARCHAR(128) DEFAULT NULL COMMENT '原交换机',
    source_queue VARCHAR(128) DEFAULT NULL COMMENT '原队列',
    routing_key VARCHAR(128) DEFAULT NULL COMMENT '原路由键',
    payload TEXT NOT NULL COMMENT '原始消息体JSON',
    error_reason TEXT DEFAULT NULL COMMENT '失败原因或x-death信息',
    retry_count INT NOT NULL DEFAULT 0 COMMENT '已人工重试次数',
    max_retry_count INT NOT NULL DEFAULT 3 COMMENT '最大重试次数，超过后标记人工处理',
    status TINYINT NOT NULL DEFAULT 0 COMMENT '0待重试，1重试中，2重试成功，3重试失败，4需人工处理',
    next_retry_time DATETIME DEFAULT NULL COMMENT '下次建议重试时间',
    last_retry_time DATETIME DEFAULT NULL COMMENT '最近重试时间',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_message_id (message_id),
    KEY idx_status_time (status, create_time),
    KEY idx_status_retry_time (status, next_retry_time) COMMENT ,
    KEY idx_retry_time (next_retry_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='失败消息表';

INSERT INTO user_info (username, password, phone, role, status) VALUES
('admin', '{noop}123456', '13900000000', 'ADMIN', 1),
('alice', '{noop}123456', '13800138000', 'USER', 1);

INSERT INTO product (name, description, price, stock, status) VALUES
('iPhone 15 Pro', '普通商品，用于验证商品详情、下单和库存扣减。', 7999.00, 100, 1),
('机械键盘', '普通商品，用于验证并发下单库存兜底。', 399.00, 50, 1),
('降噪耳机', '普通商品，用于验证订单支付和取消。', 899.00, 80, 1),
('秒杀测试手机', '秒杀商品，用于验证库存冻结、Redis 预热、Lua 原子扣减和 MQ 异步下单。', 4999.00, 100, 1);
