package com.example.notehub.vo;

import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 角色信息 VO。
 */
@Data
public class RoleVO {

    private Long id;

    private String roleName;

    private String roleCode;

    private String description;

    /**
     * 是否为内置角色（admin / user），内置角色不可删除
     */
    private Boolean builtin;

    private OffsetDateTime createdAt;
}
