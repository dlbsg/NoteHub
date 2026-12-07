package com.example.notehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.notehub.common.VectorTypeHandler;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 文档切片实体，映射数据库表 document_chunk。
 *
 * <p>把一篇长文档切成若干小片段，每个片段后续单独向量化、单独检索，
 * 提高向量检索的精度。字段说明：
 * <ul>
 *   <li>chunk_index：切片在文档内的序号（从 0 开始），与 document_id 组成唯一约束</li>
 *   <li>content：切片文本</li>
 *   <li>token_count：切片的 token 估算值（本阶段用字符数粗略估算）</li>
 *   <li>embedding：切片向量（阶段五向量化后填充，本阶段为空）</li>
 * </ul>
 */
@Data
@TableName("document_chunk")
public class DocumentChunk {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属文档 ID（关联 knowledge_document.id）
     */
    private Long documentId;

    /**
     * 所属知识库 ID（关联 knowledge_base.id）
     */
    private Long knowledgeBaseId;

    /**
     * 切片序号（从 0 开始）
     */
    private Integer chunkIndex;

    /**
     * 切片文本
     */
    private String content;

    /**
     * token 估算值（本阶段用字符数粗略估算）
     */
    private Integer tokenCount;

    /**
     * 切片向量（float[]，对应 pgvector 的 vector 类型）。
     *
     * <p>阶段五向量化后填充，维度由 notehub.embedding.dimensions 决定（默认 1024）。
     * 通过 {@link VectorTypeHandler} 完成 float[] 与 vector 类型之间的转换。</p>
     */
    @TableField(typeHandler = VectorTypeHandler.class)
    private float[] embedding;

    /**
     * 扩展元数据（jsonb）
     */
    private String metadata;

    /**
     * 检索时的相似度得分（非表字段，仅用于语义检索结果回传）。
     *
     * <p>对应 pgvector 的余弦距离转相似度（1 - distance），由检索 SQL 计算后映射到此字段。</p>
     */
    @TableField(exist = false)
    private Double score;

    private OffsetDateTime createdAt;
}
