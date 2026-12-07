-- ============================================================
-- NoteHub 向量化检索数据库变更（阶段五）
-- 说明：为 document_chunk 表新增向量列，用于语义检索。
-- 变更内容：
--   1. 启用 pgvector 扩展（PostgreSQL 向量能力）
--   2. document_chunk 表新增 embedding 列，类型 vector(1024)
--   3. 为 embedding 列建立 HNSW 索引，加速近似最近邻检索
-- 影响范围：仅 ALTER 表加列 + 建索引，不删除、不修改现有数据；
--          幂等（重复执行会因列/索引已存在而报错，可忽略或先 DROP 重跑）。
-- 前置条件：PostgreSQL 已安装 pgvector 扩展包（通常随 pg 分发包或单独安装）。
-- 执行方式：Navicat 或 psql 连接 NoteHub 库后执行本文件。
-- 关联表：document_chunk（文档切片表）。
-- 向量维度说明：1024，与智谱 embedding-3 配置的 dimensions 保持一致，
--          修改维度前必须先重建向量列。
-- ============================================================

-- 1. 启用 pgvector 扩展
CREATE EXTENSION IF NOT EXISTS vector;

-- 2. 新增向量列（若已存在会报错，可跳过）
ALTER TABLE document_chunk
    ADD COLUMN IF NOT EXISTS embedding vector(1024);

-- 3. 建立 HNSW 向量索引（加速余弦相似度近似最近邻检索）
--    vector_cosine_ops 使用余弦距离，与检索语义一致
CREATE INDEX IF NOT EXISTS idx_document_chunk_embedding
    ON document_chunk
    USING hnsw (embedding vector_cosine_ops);
