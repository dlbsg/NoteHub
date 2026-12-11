package com.example.notehub.vo;

import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 聊天会话返回 VO。
 */
@Data
public class ChatSessionVO {

    private Long id;

    private Long knowledgeBaseId;

    private String title;

    private String modelName;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;
}
