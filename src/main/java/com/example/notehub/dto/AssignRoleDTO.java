package com.example.notehub.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 给用户分配/取消角色请求 DTO。
 */
@Data
public class AssignRoleDTO {

    @NotNull(message = "用户 ID 不能为空")
    private Long userId;

    @NotNull(message = "角色 ID 不能为空")
    private Long roleId;
}
