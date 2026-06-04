# FlashMall：高并发秒杀交易系统

项目覆盖普通电商链路、Redis 秒杀库存预扣、Lua 原子扣减、RabbitMQ 异步下单、库存冻结、幂等控制、死信补偿、接口限流、缓存优化和 JMeter 压测。



---

## 1. 技术栈

| 分类 | 技术 |
|---|---|
| 后端框架 | Spring Boot 3.x, Spring MVC, Validation |
| ORM | MyBatis-Plus |
| 数据库 | MySQL 8.0 |
| 缓存 / 原子扣减 | Redis 7.2, Lua |
| 消息队列 | RabbitMQ 3.13 Management |
| 权限 | Token + `UserContext` + `@RequireRole` |
| 限流 | Redis 固定窗口限流 + `@RateLimit` |
| 压测 | JMeter 5.6.3 |
| 部署 | Docker Compose |
| JDK | 17 |

---

## 2. 核心能力

### 普通电商链路

- 用户注册 / 登录 / Token 鉴权
- 商品分页 / 商品详情
- Redis 商品详情缓存
- 普通订单创建
- 数据库条件扣减库存，防止普通下单超卖
- 订单查询 / 支付 / 取消
- 订单取消回补普通库存

### 秒杀链路

- 管理员创建秒杀活动
- 创建活动时从 `product.stock` 冻结库存到 `seckill_activity.available_stock`
- 秒杀活动预热到 Redis
- Redis + Lua 原子判断库存、重复参与、扣减库存
- RabbitMQ 异步创建订单，削峰填谷
- MySQL 条件扣减秒杀库存兜底
- `seckill_order` 唯一索引防止重复秒杀
- 秒杀结果缓存，支持前端轮询

### 一致性与补偿

- MQ 消息 `messageId` 消费幂等
- RabbitMQ 手动 ACK / NACK / Reject
- 死信队列 DLQ
- `DeadLetterConsumer` 定时扫描死信队列
- `failed_message` 失败消息落库
- 管理员人工重试 / 标记人工处理
- 超过最大重试次数后转人工处理

### 优化

- 商品详情缓存
- 秒杀活动缓存
- SQL 联合索引
- Tomcat 参数调优
- Hikari 连接池调优
- RabbitMQ 消费并发调优
- Redis 固定窗口接口限流
- JMeter 压测脚本和报告模板

---

## 3. 快速启动

### 3.1 启动依赖

```bash
docker compose up -d
```

依赖服务：

| 服务 | 地址 | 账号 |
|---|---|---|
| MySQL | `localhost:3306` | `root/root` |
| Redis | `localhost:6379` | 无密码 |
| RabbitMQ | `localhost:5672` | `flashmall/flashmall` |
| RabbitMQ 管理后台 | `http://localhost:15672` | `flashmall/flashmall` |



### 3.2 启动后端

```bash
mvn spring-boot:run
```

默认地址：

```text
http://localhost:8080
```

### 3.3 初始化账号

| 角色 | 用户名 | 密码 |
|---|---|---|
| 管理员 | `admin` | `123456` |
| 普通用户 | `alice` | `123456` |

初始化账号密码使用 `{noop}123456`，方便本地展示；普通注册用户密码使用 BCrypt。

---

## 4. 接口使用

### Step 1：管理员登录

```http
POST /api/user/login
```

```json
{
  "username": "admin",
  "password": "123456"
}
```

保存返回的 `token`。

### Step 2：创建商品

```http
POST /api/admin/product
Authorization: Bearer <admin-token>
```

```json
{
  "name": "秒杀演示商品",
  "description": "用于秒杀演示",
  "price": 3999.00,
  "stock": 100
}
```

### Step 3：创建秒杀活动并冻结库存

```http
POST /api/admin/seckill/activity
Authorization: Bearer <admin-token>
```

```json
{
  "productId": 4,
  "seckillPrice": 1999.00,
  "totalStock": 20,
  "startTime": "2026-06-03T00:00:00",
  "endTime": "2026-12-31T23:59:59"
}
```

创建成功后：

```text
product.stock 减少 20
seckill_activity.available_stock = 20
```

### Step 4：预热 Redis 秒杀库存

```http
POST /api/admin/seckill/activity/{activityId}/preheat
Authorization: Bearer <admin-token>
```

验证 Redis：

```bash
docker exec -it flashmall-redis redis-cli GET seckill:stock:{activityId}
```

### Step 5：普通用户秒杀

```http
POST /api/seckill/{activityId}
Authorization: Bearer <user-token>
```

接口快速返回“排队中”，后续由 MQ 消费者异步创建订单。

### Step 6：查询秒杀结果

```http
GET /api/seckill/result/{activityId}
Authorization: Bearer <user-token>
```

可能状态：

```text
PROCESSING / SUCCESS / FAIL / STOCK_NOT_ENOUGH / REPEAT
```

---



## 5. 项目结构

```text
flashmall__
├── docker-compose.yml
├── pom.xml
├── scripts
│   └── init.sql
├── docs
│   ├── api.md
│   ├── api-test.http
│   └── jmeter
└── src/main/java/com/flashmall
    ├── common
    ├── user
    ├── product
    ├── order
    ├── seckill
    └── failedmessage
```



