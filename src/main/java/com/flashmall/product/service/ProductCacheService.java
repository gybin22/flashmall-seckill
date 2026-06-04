package com.flashmall.product.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flashmall.product.entity.Product;
import com.flashmall.product.mapper.ProductMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 商品详情缓存服务。
 *
 * 解决问题：
 * 热点商品详情页在秒杀开始前后会被频繁访问，如果每次都查 MySQL，会造成读压力。
 *
 * 缓存策略：
 * 1. 先查 Redis。
 * 2. 命中则直接返回。
 * 3. 未命中查 MySQL。
 * 4. 查到商品则写 Redis。
 * 5. 查不到则缓存短 TTL 的 NULL，防止缓存穿透。
 */
@Service
public class ProductCacheService {

    private static final String PRODUCT_DETAIL_KEY_PREFIX = "product:detail:";
    private static final String NULL_VALUE = "NULL";

    private static final Duration PRODUCT_TTL = Duration.ofMinutes(30);
    private static final Duration NULL_TTL = Duration.ofMinutes(3);

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final ProductMapper productMapper;

    public ProductCacheService(StringRedisTemplate stringRedisTemplate,
                               ObjectMapper objectMapper,
                               ProductMapper productMapper) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
        this.productMapper = productMapper;
    }

    public Product getProductById(Long productId) {
        String key = PRODUCT_DETAIL_KEY_PREFIX + productId;
        String cached = stringRedisTemplate.opsForValue().get(key);

        if (NULL_VALUE.equals(cached)) {
            return null;
        }

        if (cached != null && !cached.isBlank()) {
            try {
                return objectMapper.readValue(cached, Product.class);
            } catch (Exception e) {
                // 缓存反序列化失败时删除脏缓存，回源数据库。
                stringRedisTemplate.delete(key);
            }
        }

        Product product = productMapper.selectById(productId);
        if (product == null) {
            stringRedisTemplate.opsForValue().set(key, NULL_VALUE, NULL_TTL);
            return null;
        }

        try {
            stringRedisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(product), PRODUCT_TTL);
        } catch (Exception ignored) {
            // 缓存写入失败不能影响主流程。
        }

        return product;
    }

    public void evictProduct(Long productId) {
        stringRedisTemplate.delete(PRODUCT_DETAIL_KEY_PREFIX + productId);
    }
}
