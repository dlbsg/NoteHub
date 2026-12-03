package com.example.notehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 用户-角色关联实体，对应 sys_user_role 表。
 *
 * <p>多对多关系：一个用户可以有多个角色，一个角色可以分配给多个用户。</p>
 */
@Data
@TableName("sys_user_role")
public class SysUserRole {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long roleId;

    private OffsetDateTime createdAt;
}
