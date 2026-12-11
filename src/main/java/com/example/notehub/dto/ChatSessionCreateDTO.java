package com.example.notehub.dto;

import lombok.Data;

/**
 * 创建会话请求 DTO。
 */
@Data
public class ChatSessionCreateDTO {

    /**
     * 可选：会话默认检索的知识库 ID，不传表示跨全部知识库
     */
    private Long knowledgeBaseId;
}
