package com.example.notehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建角色请求 DTO。
 */
@Data
public class RoleCreateDTO {

    @NotBlank(message = "角色名称不能为空")
    @Size(max = 50, message = "角色名称长度不能超过50位")
    private String roleName;

    @NotBlank(message = "角色编码不能为空")
    @Size(max = 50, message = "角色编码长度不能超过50位")
    @Pattern(regexp = "[a-zA-Z][a-zA-Z0-9_]*", message = "角色编码只能包含字母、数字和下划线，且以字母开头")
    private String roleCode;

    @Size(max = 255, message = "角色描述长度不能超过255位")
    private String description;
}
