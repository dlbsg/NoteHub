package com.example.notehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 知识库文档实体，映射数据库表 knowledge_document。
 *
 * <p>一条记录代表用户上传到某个知识库的一份文档。
 * 字段说明：
 * <ul>
 *   <li>title：文档标题（默认取文件名，可自定义）</li>
 *   <li>file_name：原始文件名（含扩展名）</li>
 *   <li>file_url：文件在存储系统中的相对路径</li>
 *   <li>content：解析出的全文（本阶段上传时为空，后续解析阶段填充）</li>
 *   <li>status：文档状态，PENDING=待解析（本阶段上传后置为此值）</li>
 *   <li>chunk_count：切片数量（后续切片阶段维护）</li>
 *   <li>deleted：软删除标记（0=未删除，1=已删除）</li>
 * </ul>
 */
@Data
@TableName("knowledge_document")
public class KnowledgeDocument {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属知识库 ID（关联 knowledge_base.id）
     */
    private Long knowledgeBaseId;

    /**
     * 上传用户 ID（关联 sys_user.id）
     */
    private Long userId;

    /**
     * 文档标题
     */
    private String title;

    /**
     * 原始文件名（含扩展名）
     */
    private String fileName;

    /**
     * 文件类型（扩展名，小写）
     */
    private String fileType;

    /**
     * 文件大小（字节）
     */
    private Long fileSize;

    /**
     * 文件相对路径（相对存储根目录）
     */
    private String fileUrl;

    /**
     * 解析出的全文内容
     */
    private String content;

    /**
     * 文档状态：PENDING=待解析
     */
    private String status;

    /**
     * 切片数量
     */
    private Integer chunkCount;

    /**
     * 解析失败时的错误信息
     */
    private String errorMessage;

    /**
     * 扩展元数据（jsonb）
     */
    private String metadata;

    /**
     * 软删除标记：0=未删除，1=已删除
     */
    private Integer deleted;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;
}
