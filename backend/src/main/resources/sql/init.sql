-- 创建数据库
CREATE DATABASE IF NOT EXISTS aiapp DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE aiapp;

-- 用户表
CREATE TABLE IF NOT EXISTS `user` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `username` VARCHAR(50) NOT NULL UNIQUE COMMENT '用户名',
    `password` VARCHAR(100) NOT NULL COMMENT '加密密码',
    `email` VARCHAR(100) COMMENT '邮箱',
    `avatar` VARCHAR(200) COMMENT '头像URL',
    `role` VARCHAR(20) DEFAULT 'USER' COMMENT '角色: USER/ADMIN',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 对话会话表
CREATE TABLE IF NOT EXISTS `conversation` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NOT NULL COMMENT '所属用户ID',
    `title` VARCHAR(100) DEFAULT '新对话' COMMENT '会话标题',
    `model` VARCHAR(50) DEFAULT 'qwen2.5:7b' COMMENT '使用的AI模型',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_user_id (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 消息表
CREATE TABLE IF NOT EXISTS `message` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `conversation_id` BIGINT NOT NULL COMMENT '所属会话ID',
    `role` VARCHAR(20) NOT NULL COMMENT '角色: user/assistant',
    `content` TEXT NOT NULL COMMENT '消息内容',
    `tokens` INT DEFAULT 0 COMMENT '消耗token数',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_conversation_id (`conversation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 知识库表
CREATE TABLE IF NOT EXISTS `knowledge_base` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NOT NULL COMMENT '所属用户ID',
    `name` VARCHAR(100) NOT NULL COMMENT '知识库名称',
    `description` VARCHAR(500) COMMENT '描述',
    `doc_count` INT DEFAULT 0 COMMENT '文档数量',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_user_id (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 知识文档表
CREATE TABLE IF NOT EXISTS `knowledge_doc` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `kb_id` BIGINT NOT NULL COMMENT '所属知识库ID',
    `filename` VARCHAR(200) NOT NULL COMMENT '文件名',
    `content` LONGTEXT COMMENT '文档内容（分块存储）',
    `chunk_index` INT DEFAULT 0 COMMENT '分块索引',
    `word_count` INT DEFAULT 0 COMMENT '词数',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_kb_id (`kb_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 绘画记录表
CREATE TABLE IF NOT EXISTS `draw_record` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NOT NULL COMMENT '所属用户ID',
    `prompt` TEXT NOT NULL COMMENT '绘画提示词',
    `prompt_en` TEXT COMMENT '英文提示词',
    `image_url` VARCHAR(500) COMMENT '生成图片URL',
    `width` INT DEFAULT 512,
    `height` INT DEFAULT 512,
    `style` VARCHAR(50) DEFAULT 'realistic',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_id (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 插入默认管理员账户（密码: admin123）
INSERT IGNORE INTO `user` (`username`, `password`, `email`, `role`)
VALUES ('admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBpwTTyU4TZQCG', 'admin@aiapp.com', 'ADMIN');
