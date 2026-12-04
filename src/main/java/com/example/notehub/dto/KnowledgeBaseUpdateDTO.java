package com.example.notehub.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改知识库请求 DTO。
 *
 * <p>名称、描述、图标均为可选（不传则不修改），
 * 但名称若传了则不能为空字符串。</p>
 */
@Data
public class KnowledgeBaseUpdateDTO {

    @Size(max = 100, message = "知识库名称长度不能超过100位")
    private String name;

    @Size(max = 500, message = "知识库描述长度不能超过500位")
    private String description;

    @Size(max = 500, message = "图标长度不能超过500位")
    private String icon;
}
