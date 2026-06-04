# 接口文档

统一响应格式：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

鉴权方式：

```http
Authorization: Bearer <token>
```

角色：

| 角色 | 说明 |
|---|---|
| `USER` | 普通用户 |
| `ADMIN` | 管理员 |

---

## 1. 用户接口

### 1.1 注册

```http
POST /api/user/register
Content-Type: application/json
```

```json
{
  "username": "user001",
  "password": "123456",
  "phone": "13900000001"
}
```

用途：创建普通用户。

### 1.2 登录

```http
POST /api/user/login
Content-Type: application/json
```

```json
{
  "username": "admin",
  "password": "123456"
}
```

返回：

```json
{
  "token": "...",
  "userId": 1,
  "username": "admin",
  "role": "ADMIN"
}
```

### 1.3 当前用户信息

```http
GET /api/user/info
Authorization: Bearer <token>
```

用途：验证 token、获取当前用户身份。

---

## 2. 商品接口

### 2.1 商品分页

```http
GET /api/product/page?pageNo=1&pageSize=10&keyword=手机
```

说明：公共读接口，已加 IP 级限流。

### 2.2 商品详情

```http
GET /api/product/{productId}
```

说明：优先查 Redis `product:detail:{productId}`，未命中回源 MySQL。

### 2.3 管理员创建商品

```http
POST /api/admin/product
Authorization: Bearer <admin-token>
Content-Type: application/json
```

```json
{
  "name": "秒杀演示商品",
  "description": "用于演示库存冻结和秒杀",
  "price": 3999.00,
  "stock": 100
}
```

权限：`ADMIN`。

---

## 3. 普通订单接口

### 3.1 创建普通订单

```http
POST /api/order
Authorization: Bearer <user-token>
Content-Type: application/json
```

```json
{
  "productId": 1,
  "quantity": 1
}
```

说明：使用 MySQL 条件更新扣减普通库存：

```sql
UPDATE product
SET stock = stock - ?
WHERE id = ? AND stock >= ? AND status = 1
```

### 3.2 订单详情

```http
GET /api/order/{orderNo}
Authorization: Bearer <user-token>
```

### 3.3 订单分页

```http
GET /api/order/page?pageNo=1&pageSize=10
Authorization: Bearer <user-token>
```

### 3.4 支付订单

```http
POST /api/order/{orderNo}/pay
Authorization: Bearer <user-token>
```

### 3.5 取消订单

```http
POST /api/order/{orderNo}/cancel
Authorization: Bearer <user-token>
```

说明：仅待支付订单可取消，取消后回补普通库存并删除商品缓存。

---

## 4. 秒杀接口

### 4.1 管理员创建秒杀活动

```http
POST /api/admin/seckill/activity
Authorization: Bearer <admin-token>
Content-Type: application/json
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

权限：`ADMIN`。

作用：从 `product.stock` 冻结 `totalStock` 到秒杀活动库存。

### 4.2 管理员预热活动库存

```http
POST /api/admin/seckill/activity/{activityId}/preheat
Authorization: Bearer <admin-token>
```

作用：将 `seckill_activity.available_stock` 写入 Redis：

```text
seckill:stock:{activityId}
```

### 4.3 管理员取消活动

```http
POST /api/admin/seckill/activity/{activityId}/cancel
Authorization: Bearer <admin-token>
```

作用：释放未售出的 `available_stock` 回 `product.stock`。

### 4.4 活动详情

```http
GET /api/seckill/activity/{activityId}
```

说明：公共读接口，走活动缓存并加 IP 级限流。

### 4.5 秒杀下单

```http
POST /api/seckill/{activityId}
Authorization: Bearer <user-token>
```

说明：

1. 用户级限流：1 秒 1 次。
2. Redis Lua 原子判断库存和重复参与。
3. Redis 预扣成功后发送 RabbitMQ。
4. 接口快速返回“排队中”。
5. MQ 消费者异步创建订单。

### 4.6 秒杀结果查询

```http
GET /api/seckill/result/{activityId}
Authorization: Bearer <user-token>
```

状态：

| 状态 | 说明 |
|---|---|
| `PROCESSING` | 排队中 |
| `SUCCESS` | 秒杀成功 |
| `FAIL` | 秒杀失败 |
| `STOCK_NOT_ENOUGH` | 库存不足 |
| `REPEAT` | 重复参与 |

---

## 5. 失败消息后台

全部需要 `ADMIN`。

### 5.1 查询失败消息

```http
GET /api/admin/failed-messages?pageNo=1&pageSize=10&status=0
Authorization: Bearer <admin-token>
```

### 5.2 人工重试

```http
POST /api/admin/failed-messages/{id}/retry
Authorization: Bearer <admin-token>
```

作用：将 `failed_message.payload` 重新投递到秒杀订单交换机。

### 5.3 标记人工处理

```http
POST /api/admin/failed-messages/{id}/manual-required?reason=需要人工核查
Authorization: Bearer <admin-token>
```
