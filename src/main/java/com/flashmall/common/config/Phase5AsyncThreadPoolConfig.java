package com.flashmall.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;


@EnableAsync
@Configuration
public class Phase5AsyncThreadPoolConfig {

    @Bean("seckillOrderExecutor")
    public Executor seckillOrderExecutor(
            @Value("${flashmall.executor.seckill.core-size:8}") int coreSize,
            @Value("${flashmall.executor.seckill.max-size:32}") int maxSize,
            @Value("${flashmall.executor.seckill.queue-capacity:1000}") int queueCapacity
    ) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("seckill-order-");
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setKeepAliveSeconds(60);

        // 队列满时由提交任务的线程执行，避免直接丢任务；同时对上游形成反压。
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());

        executor.initialize();
        return executor;
    }
}
