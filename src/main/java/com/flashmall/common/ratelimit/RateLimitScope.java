package com.flashmall.common.ratelimit;

/**
 * 限流维度。
 *
 * USER   ：按登录用户限流，适合防止同一用户疯狂点击秒杀按钮。
 * IP     ：按客户端 IP 限流，适合未登录接口或公共查询接口。
 * GLOBAL ：全局限流，适合保护某个热点接口的总入口流量。
 */
public enum RateLimitScope {
    USER,
    IP,
    GLOBAL
}
