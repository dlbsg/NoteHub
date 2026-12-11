package com.example.notehub.vo;

import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 聊天消息返回 VO。
 */
@Data
public class ChatMessageVO {

    private Long id;

    private Long sessionId;

    /**
     * 角色：user / assistant
     */
    private String role;

    private String content;

    private OffsetDateTime createdAt;
}
