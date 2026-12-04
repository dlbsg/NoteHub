package com.example.notehub.vo;

import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 知识库文档返回 VO。
 *
 * <p>不暴露内部字段（deleted 软删除标记），
 * content 全文在列表场景下由 Service 层通过 select 排除，避免返回大字段。</p>
 */
@Data
public class KnowledgeDocumentVO {

    private Long id;

    private Long knowledgeBaseId;

    private Long userId;

    private String title;

    private String fileName;

    private String fileType;

    private Long fileSize;

    private String status;

    private Integer chunkCount;

    private String content;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;
}
