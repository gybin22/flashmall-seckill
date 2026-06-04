package com.flashmall;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.flashmall.**.mapper") // 扫描所有 Mapper 接口，让 MyBatis-Plus 能找到数据库访问层。
@EnableScheduling // 开启定时任务，例如 DeadLetterConsumer 定时扫描死信队列。
public class FlashMallApplication {

    public static void main(String[] args) {
        SpringApplication.run(FlashMallApplication.class, args);
    }
}
