package com.example.notehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 角色实体，对应 sys_role 表。
 */
@Data
@TableName("sys_role")
public class SysRole {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 角色名称（展示用，如"管理员"）
     */
    private String roleName;

    /**
     * 角色编码（程序判断用，如"admin"、"user"）
     */
    private String roleCode;

    /**
     * 角色描述
     */
    private String description;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;
}
