package com.example.notehub.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * AI 问答请求 DTO。
 */
@Data
public class ChatAskDTO {

    /**
     * 会话 ID（必填，问答发生在某个会话内）
     */
    @NotNull(message = "会话 ID 不能为空")
    private Long sessionId;

    /**
     * 用户本轮问题
     */
    @NotBlank(message = "问题不能为空")
    @Size(max = 1000, message = "问题不能超过 1000 字")
    private String question;

    /**
     * 检索切片数（可选，1~20，不传用配置默认值）
     */
    @Min(value = 1, message = "topK 不能小于 1")
    @Max(value = 20, message = "topK 不能大于 20")
    private Integer topK;
}
