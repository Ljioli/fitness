package com.fitness;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 基于RAG的运动康复辅助系统 —— 后端服务启动类
 */
@SpringBootApplication
@MapperScan("com.fitness.mapper")
public class FitnessApplication {
    public static void main(String[] args) {
        SpringApplication.run(FitnessApplication.class, args);
        System.out.println("=== fitness-backend 启动成功，端口 8080 ===");
    }
}
