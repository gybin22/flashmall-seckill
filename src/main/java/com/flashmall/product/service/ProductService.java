package com.flashmall.product.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.flashmall.product.dto.ProductCreateRequest;
import com.flashmall.product.entity.Product;

/** 商品业务接口：定义商品创建、商品详情、商品分页查询能力。 */
public interface ProductService {
    /** 管理员创建商品，返回新商品 ID。 */
    Long createProduct(ProductCreateRequest request);

    /** 查询商品详情，内部会优先走 Redis 缓存。 */
    Product getProduct(Long productId);

    /** 分页查询商品列表，可按 keyword 做简单搜索。 */
    Page<Product> pageProducts(long pageNo, long pageSize, String keyword);
}
