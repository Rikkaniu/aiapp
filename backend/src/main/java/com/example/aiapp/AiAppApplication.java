package com.example.aiapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * AI助手平台主启动类
 * 功能：AI对话 / RAG知识库 / AI绘画 / 用户管理 / 历史记录
 */
@SpringBootApplication
public class AiAppApplication {
    public static void main(String[] args) {
        SpringApplication.run(AiAppApplication.class, args);
        System.out.println("==============================================");
        System.out.println("  AI助手平台启动成功！");
        System.out.println("  前端地址: http://localhost:5173");
        System.out.println("  后端接口: http://localhost:8080/api");
        System.out.println("==============================================");
    }
}
