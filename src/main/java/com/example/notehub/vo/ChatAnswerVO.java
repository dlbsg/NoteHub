package com.example.notehub.vo;

import lombok.Data;

import java.util.List;

/**
 * 一次问答的返回结果。
 *
 * <p>除模型生成的答案外，附带本轮用到的知识库片段（引用来源），
 * 前端可据此展示"答案 + 参考出处"，让回答可溯源。</p>
 */
@Data
public class ChatAnswerVO {

    /**
     * 会话 ID
     */
    private Long sessionId;

    /**
     * 用户消息 ID
     */
    private Long userMessageId;

    /**
     * 助手回答消息 ID
     */
    private Long assistantMessageId;

    /**
     * 模型生成的回答文本
     */
    private String answer;

    /**
     * 本次回答引用的检索切片（含来源文档/知识库、相似度）
     */
    private List<SearchResultVO> sources;
}
