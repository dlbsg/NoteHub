package com.example.notehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.DocumentChunkMapper;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.vo.SearchResultVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 语义检索服务：把用户查询向量化，再用 pgvector 余弦相似度检索相关切片。
 *
 * <p>流程：解析当前用户 → 向量化查询文本 → 调 Mapper 做 Top-K 检索 → 返回命中结果。
 * 检索范围限定在当前用户拥有的、未删除的文档切片，可选按知识库过滤。</p>
 */
@Service
public class SearchService {

    private final DocumentChunkMapper documentChunkMapper;
    private final SysUserMapper sysUserMapper;
    private final EmbeddingService embeddingService;

    /**
     * 默认相似度阈值（配置注入）。低于该分数的切片不返回。
     */
    @Value("${notehub.search.min-score:0.0}")
    private double defaultMinScore;

    public SearchService(DocumentChunkMapper documentChunkMapper,
                         SysUserMapper sysUserMapper,
                         EmbeddingService embeddingService) {
        this.documentChunkMapper = documentChunkMapper;
        this.sysUserMapper = sysUserMapper;
        this.embeddingService = embeddingService;
    }

    /**
     * 执行语义检索，使用配置中的默认相似度阈值。
     *
     * <p>保留此重载供内部调用（如 RAG 问答），无需调用方关心阈值。</p>
     *
     * @param username        当前登录用户名（用户隔离）
     * @param query           查询文本
     * @param knowledgeBaseId 可选知识库 ID，null 表示跨知识库检索
     * @param topK            返回结果数量
     * @return 命中切片列表，按相似度降序
     */
    public List<SearchResultVO> search(String username, String query,
                                       Long knowledgeBaseId, int topK) {
        return search(username, query, knowledgeBaseId, topK, defaultMinScore);
    }

    /**
     * 执行语义检索，可指定相似度阈值。
     *
     * @param username        当前登录用户名（用户隔离）
     * @param query           查询文本
     * @param knowledgeBaseId 可选知识库 ID，null 表示跨知识库检索
     * @param topK            返回结果数量
     * @param minScore        相似度阈值，低于该分数的切片不返回；null 表示不过滤
     * @return 命中切片列表，按相似度降序
     */
    public List<SearchResultVO> search(String username, String query,
                                       Long knowledgeBaseId, int topK, Double minScore) {
        // 1. 解析用户
        Long userId = resolveUserId(username);

        // 2. 向量化查询文本
        float[] queryVector = embeddingService.embed(query);

        // 3. 检索（带相似度阈值过滤）
        return documentChunkMapper.search(toVectorString(queryVector), userId,
                knowledgeBaseId, minScore, topK);
    }

    /**
     * 根据用户名解析用户 ID。
     */
    private Long resolveUserId(String username) {
        QueryWrapper<SysUser> wrapper = new QueryWrapper<>();
        wrapper.eq("username", username);
        SysUser user = sysUserMapper.selectOne(wrapper);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return user.getId();
    }

    /**
     * 把 float[] 转成 pgvector 文本格式 "[x,y,z]"，供 SQL 的 ::vector 转换使用。
     */
    private String toVectorString(float[] vector) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        sb.append(']');
        return sb.toString();
    }
}
