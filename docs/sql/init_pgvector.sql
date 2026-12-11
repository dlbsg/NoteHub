-- ============================================================
-- NoteHub 向量化检索数据库变更（阶段五）
-- 说明：为 document_chunk 表准备向量列，用于语义检索。
-- 变更内容：
--   1. 启用 pgvector 扩展（PostgreSQL 向量能力）
--   2. 把 document_chunk.embedding 列调整为 vector(1024) 类型
--      （兼容两种初始状态：列不存在则创建；列已存在但为 text 则转换）
--   3. 为 embedding 列建立 HNSW 索引，加速近似最近邻检索
-- 影响范围：仅调整 1 个列的类型 + 建索引，不删除表、不删除数据；
--          幂等（重复执行不会报错或产生重复）。
-- 前置条件：PostgreSQL 已安装 pgvector 扩展包。
-- 执行方式：Navicat 或 psql 连接 NoteHub 库后执行本文件。
-- 关联表：document_chunk（文档切片表）。
-- 向量维度说明：1024，与智谱 embedding-3 配置的 dimensions 保持一致，
--          修改维度前必须先重建向量列。
--
-- 历史说明：阶段三时 embedding 曾按 String 建成 text 列。若该列存有
--          非 pgvector 格式的内容，类型转换会失败，需先人工清理数据。
--          当前 document_chunk 表为空，转换安全。
-- ============================================================

-- 1. 启用 pgvector 扩展
CREATE EXTENSION IF NOT EXISTS vector;

-- 2. 调整 embedding 列为 vector(1024)
--    用 DO 块兼容"列不存在"和"列已存在但是 text"两种情况
DO $$
BEGIN
    -- 情况 A：列不存在 -> 直接创建 vector(1024)
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'document_chunk' AND column_name = 'embedding'
    ) THEN
        ALTER TABLE document_chunk ADD COLUMN embedding vector(1024);

    -- 情况 B：列存在但不是 vector 类型 -> 转换类型
    ELSIF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'document_chunk' AND column_name = 'embedding'
          AND udt_name <> 'vector'
    ) THEN
        ALTER TABLE document_chunk
            ALTER COLUMN embedding TYPE vector(1024)
            USING CASE
                WHEN embedding IS NULL OR trim(embedding) = '' THEN NULL
                ELSE embedding::vector(1024)
            END;
    END IF;
    -- 情况 C：列已是 vector 类型 -> 不做任何操作（幂等）
END $$;

-- 3. 建立 HNSW 向量索引（加速余弦相似度近似最近邻检索）
--    vector_cosine_ops 使用余弦距离，与检索语义一致
CREATE INDEX IF NOT EXISTS idx_document_chunk_embedding
    ON document_chunk
    USING hnsw (embedding vector_cosine_ops);
