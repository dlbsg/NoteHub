package com.example.notehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建知识库请求 DTO。
 */
@Data
public class KnowledgeBaseCreateDTO {

    @NotBlank(message = "知识库名称不能为空")
    @Size(max = 100, message = "知识库名称长度不能超过100位")
    private String name;

    @Size(max = 500, message = "知识库描述长度不能超过500位")
    private String description;

    @Size(max = 500, message = "图标长度不能超过500位")
    private String icon;
}
