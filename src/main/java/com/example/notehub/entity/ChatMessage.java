package com.example.notehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 聊天消息实体，映射数据库表 chat_message。
 *
 * <p>一条消息代表会话中的一轮发言，role 取值：
 * <ul>
 *   <li>user：用户提问</li>
 *   <li>assistant：大模型回答</li>
 *   <li>system：系统提示词（一般只在拼 Prompt 时使用，不落库）</li>
 * </ul>
 * </p>
 */
@Data
@TableName("chat_message")
public class ChatMessage {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属会话 ID
     */
    private Long sessionId;

    /**
     * 角色：user / assistant / system
     */
    private String role;

    /**
     * 消息文本
     */
    private String content;

    /**
     * 生成该消息的模型名（用户消息为 null）
     */
    private String modelName;

    /**
     * 输入 token 数（预留，本阶段大模型响应未解析该字段）
     */
    private Integer promptTokens;

    /**
     * 输出 token 数（预留）
     */
    private Integer completionTokens;

    /**
     * 扩展元数据（jsonb），本阶段可用于存放引用来源等信息
     */
    private String metadata;

    private OffsetDateTime createdAt;
}
