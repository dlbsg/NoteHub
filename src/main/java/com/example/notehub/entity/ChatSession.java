package com.example.notehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * 聊天会话实体，映射数据库表 chat_session。
 *
 * <p>一个会话代表一段连续的多轮对话，归属于某个用户，可选关联一个知识库作为默认检索范围。
 * 字段说明：
 * <ul>
 *   <li>title：会话标题，默认"新对话"，首轮问答后可用问题摘要更新</li>
 *   <li>knowledge_base_id：关联的默认知识库（null 表示跨全部知识库检索）</li>
 *   <li>model_name：本会话使用的对话模型名</li>
 *   <li>deleted：软删除标记（0=正常，1=已删除）</li>
 * </ul>
 * </p>
 */
@Data
@TableName("chat_session")
public class ChatSession {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属用户 ID
     */
    private Long userId;

    /**
     * 关联的知识库 ID（null 表示不限定知识库）
     */
    private Long knowledgeBaseId;

    /**
     * 会话标题
     */
    private String title;

    /**
     * 使用的对话模型名
     */
    private String modelName;

    /**
     * 软删除标记
     */
    private Integer deleted;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;
}
