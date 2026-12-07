package com.example.notehub.vo;

import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 语义检索命中结果 VO。
 *
 * <p>一次检索命中的单个切片，除切片内容外附带所属文档与知识库信息，
 * 以及该切片与查询的相似度得分（score，范围约 [0,1]，越大越相关）。
 * 前端可据此展示"来源文档 + 命中片段 + 相似度"。</p>
 */
@Data
public class SearchResultVO {

    /**
     * 切片 ID
     */
    private Long chunkId;

    /**
     * 所属文档 ID
     */
    private Long documentId;

    /**
     * 所属知识库 ID
     */
    private Long knowledgeBaseId;

    /**
     * 知识库名称
     */
    private String knowledgeBaseName;

    /**
     * 文档标题
     */
    private String documentTitle;

    /**
     * 切片文本内容
     */
    private String content;

    /**
     * 相似度得分（1 - 余弦距离，越大越相关）
     */
    private Double score;

    /**
     * 切片创建时间
     */
    private OffsetDateTime createdAt;
}
