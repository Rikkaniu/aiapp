-- =====================================================
-- v2 数据库升级脚本
-- 在已有数据库上执行，不影响现有数据
-- =====================================================

-- 1. draw_record 表新增 favorite（收藏）字段
ALTER TABLE draw_record 
ADD COLUMN IF NOT EXISTS favorite TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否收藏';

-- 2. user 表确保有 avatar 和 email 字段（若之前没有）
ALTER TABLE user 
ADD COLUMN IF NOT EXISTS avatar VARCHAR(100) DEFAULT NULL COMMENT '头像';

ALTER TABLE user 
ADD COLUMN IF NOT EXISTS email VARCHAR(100) DEFAULT NULL COMMENT '邮箱';

-- 3. 查看结果
SELECT '升级完成！' AS 提示;
SELECT COLUMN_NAME, COLUMN_TYPE, COLUMN_DEFAULT 
FROM information_schema.COLUMNS 
WHERE TABLE_SCHEMA = 'aiapp' AND TABLE_NAME = 'draw_record';
