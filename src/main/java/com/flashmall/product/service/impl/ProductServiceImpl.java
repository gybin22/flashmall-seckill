package com.flashmall.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.flashmall.common.exception.BusinessException;
import com.flashmall.product.dto.ProductCreateRequest;
import com.flashmall.product.entity.Product;
import com.flashmall.product.mapper.ProductMapper;
import com.flashmall.product.service.ProductCacheService;
import com.flashmall.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 商品服务。
 */
@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductMapper productMapper;
    private final ProductCacheService productCacheService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createProduct(ProductCreateRequest request) {
        Product product = new Product();
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setStock(request.getStock());
        product.setStatus(1);
        productMapper.insert(product);

        // 新增商品通常没有旧缓存；这里仍主动删除一次，避免测试环境复用 ID 或脏缓存影响展示。
        productCacheService.evictProduct(product.getId());
        return product.getId();
    }

    @Override
    public Product getProduct(Long productId) {
        Product product = productCacheService.getProductById(productId);
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw BusinessException.of("商品不存在或已下架");
        }
        return product;
    }

    @Override
    public Page<Product> pageProducts(long pageNo, long pageSize, String keyword) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1)
                .orderByDesc(Product::getCreateTime);
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Product::getName, keyword);
        }
        return productMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
    }
}
