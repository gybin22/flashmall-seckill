package com.flashmall.product.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 商品实体类，对应数据库 product 表。Entity 类主要用于 MyBatis-Plus 和数据库表字段映射。 */
@Data
@TableName("product")
public class Product {
    /** 商品主键 ID，数据库自增生成。 */
    @TableId
    private Long id;
    /** 商品名称，展示在商品列表和订单快照中。 */
    private String name;
    /** 商品描述，用于商品详情展示。 */
    private String description;
    /** 普通商品价格。秒杀活动会单独设置 seckillPrice。 */
    private BigDecimal price;
    /** 普通可售库存。创建秒杀活动时会从这里冻结一部分库存。 */
    private Integer stock;
    /** 商品状态。1 表示上架；0 表示下架。 */
    private Integer status;
    /** 商品创建时间。 */
    private LocalDateTime createTime;
    /** 商品最近更新时间。 */
    private LocalDateTime updateTime;
}
