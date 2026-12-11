package com.example.notehub.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.notehub.entity.DocumentChunk;
import com.example.notehub.vo.SearchResultVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 文档切片 Mapper。
 *
 * <p>继承 BaseMapper 后自动拥有 MyBatis-Plus 提供的基础 CRUD 能力。
 * 语义检索使用 pgvector 的余弦距离操作符 {@code <=>}，需自定义 SQL。</p>
 */
public interface DocumentChunkMapper extends BaseMapper<DocumentChunk> {

    /**
     * 语义检索：用 pgvector 余弦距离查找与查询向量最相近的 Top-K 切片。
     *
     * <p>检索范围限定为当前用户（userId）拥有的、未删除的文档，
     * 可选按知识库（knowledgeBaseId）进一步过滤。</p>
     *
     * @param queryVector     查询向量（以 pgvector 文本格式 {@code [x,y,...]} 传入）
     * @param userId          当前用户 ID（隔离）
     * @param knowledgeBaseId 可选的知识库 ID，null 表示跨知识库检索
     * @param minScore        相似度阈值（可选），低于该分数的切片过滤掉；null 表示不过滤
     * @param limit           Top-K 数量
     * @return 命中切片列表，按相似度降序
     */
    @Select("""
            <script>
            SELECT chunk_id, document_id, knowledge_base_id, knowledge_base_name,
                   document_title, content, score, created_at
            FROM (
                SELECT c.id                                 AS chunk_id,
                       c.document_id                       AS document_id,
                       c.knowledge_base_id                 AS knowledge_base_id,
                       kb.name                             AS knowledge_base_name,
                       d.title                             AS document_title,
                       c.content                           AS content,
                       1 - (c.embedding &lt;=&gt; #{queryVector}::vector) AS score,
                       c.created_at                        AS created_at
                FROM document_chunk c
                JOIN knowledge_document d ON d.id = c.document_id
                JOIN knowledge_base kb    ON kb.id = c.knowledge_base_id
                WHERE c.embedding IS NOT NULL
                  AND d.deleted = 0
                  AND d.user_id = #{userId}
                  <if test="knowledgeBaseId != null">
                      AND c.knowledge_base_id = #{knowledgeBaseId}
                  </if>
            ) ranked
            <if test="minScore != null">
                WHERE score &gt;= #{minScore}
            </if>
            ORDER BY score DESC
            LIMIT #{limit}
            </script>
            """)
    List<SearchResultVO> search(@Param("queryVector") String queryVector,
                                @Param("userId") Long userId,
                                @Param("knowledgeBaseId") Long knowledgeBaseId,
                                @Param("minScore") Double minScore,
                                @Param("limit") int limit);
}
