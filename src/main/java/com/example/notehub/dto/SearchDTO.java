package com.example.notehub.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 语义检索请求 DTO。
 */
@Data
public class SearchDTO {

    /**
     * 查询文本（必填，非空）
     */
    @NotBlank(message = "查询内容不能为空")
    @Size(max = 500, message = "查询内容不能超过 500 字")
    private String query;

    /**
     * 可选知识库 ID，不传则跨全部知识库检索
     */
    private Long knowledgeBaseId;

    /**
     * 返回结果数量，默认 5，范围 1~50
     */
    @Min(value = 1, message = "topK 不能小于 1")
    @Max(value = 50, message = "topK 不能大于 50")
    private Integer topK = 5;
}
