package com.example.notehub.vo;

import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 知识库返回 VO。
 *
 * <p>只暴露对前端有用的字段，不暴露内部状态字段（如 deleted 软删除标记）。</p>
 */
@Data
public class KnowledgeBaseVO {

    private Long id;

    private Long userId;

    private String name;

    private String description;

    private String icon;

    private Integer documentCount;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;
}
