package com.example.notehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 知识库实体，映射数据库表 knowledge_base。
 *
 * <p>一个知识库归属于某个用户（user_id），用于沉淀该用户的文档。
 * 字段说明：
 * <ul>
 *   <li>document_count：文档数量，由文档模块维护，本阶段默认为 0</li>
 *   <li>status：状态（1=正常，其他值后续扩展）</li>
 *   <li>deleted：软删除标记（0=未删除，1=已删除）</li>
 * </ul>
 */
@Data
@TableName("knowledge_base")
public class KnowledgeBase {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属用户 ID（关联 sys_user.id）
     */
    private Long userId;

    /**
     * 知识库名称
     */
    private String name;

    /**
     * 知识库描述
     */
    private String description;

    /**
     * 图标（URL 或图标标识）
     */
    private String icon;

    /**
     * 文档数量（由文档模块维护）
     */
    private Integer documentCount;

    /**
     * 状态：1=正常
     */
    private Integer status;

    /**
     * 软删除标记：0=未删除，1=已删除
     */
    private Integer deleted;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;
}
