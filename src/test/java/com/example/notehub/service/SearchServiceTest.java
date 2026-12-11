package com.example.notehub.service;

import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.DocumentChunkMapper;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.vo.SearchResultVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 语义检索服务单元测试：验证检索编排逻辑（mock 掉 Mapper 与向量化服务）。
 *
 * <p>不依赖数据库和智谱 API，只验证：
 * 1. 查询文本被正确向量化；
 * 2. 用户被正确解析；
 * 3. 检索参数（用户 ID、知识库过滤、Top-K）被正确传递给 Mapper；
 * 4. 结果被原样返回。</p>
 */
class SearchServiceTest {

    private DocumentChunkMapper documentChunkMapper;
    private SysUserMapper sysUserMapper;
    private EmbeddingService embeddingService;
    private SearchService searchService;

    @BeforeEach
    void setUp() {
        documentChunkMapper = Mockito.mock(DocumentChunkMapper.class);
        sysUserMapper = Mockito.mock(SysUserMapper.class);
        embeddingService = Mockito.mock(EmbeddingService.class);
        searchService = new SearchService(documentChunkMapper, sysUserMapper, embeddingService);
    }

    /**
     * 正常检索：查询被向量化，结果被返回。
     */
    @Test
    void search_shouldVectorizeAndReturnResults() {
        // 准备用户
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername("alice");
        when(sysUserMapper.selectOne(org.mockito.ArgumentMatchers.any())).thenReturn(user);

        // 准备向量化结果
        float[] queryVector = new float[]{0.1f, 0.2f, 0.3f};
        when(embeddingService.embed("什么是向量检索")).thenReturn(queryVector);

        // 准备检索结果
        SearchResultVO vo = new SearchResultVO();
        vo.setChunkId(100L);
        vo.setContent("命中片段");
        when(documentChunkMapper.search(anyString(), anyLong(), isNull(), any(), anyInt()))
                .thenReturn(List.of(vo));

        List<SearchResultVO> result = searchService.search("alice", "什么是向量检索", null, 5);

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("命中片段", result.get(0).getContent());

        // 验证查询文本确实被向量化
        verify(embeddingService).embed("什么是向量检索");

        // 验证检索参数：向量转成了 pgvector 文本，用户 ID = 1，Top-K = 5
        ArgumentCaptor<String> vectorCaptor = ArgumentCaptor.forClass(String.class);
        verify(documentChunkMapper).search(vectorCaptor.capture(), eq(1L), isNull(), any(), eq(5));
        assertEquals("[0.1,0.2,0.3]", vectorCaptor.getValue());
    }

    /**
     * 指定知识库过滤：knowledgeBaseId 应传递给 Mapper。
     */
    @Test
    void search_withKnowledgeBaseId_shouldPassFilter() {
        SysUser user = new SysUser();
        user.setId(2L);
        user.setUsername("bob");
        when(sysUserMapper.selectOne(org.mockito.ArgumentMatchers.any())).thenReturn(user);
        when(embeddingService.embed(anyString())).thenReturn(new float[]{0.5f});
        when(documentChunkMapper.search(anyString(), anyLong(), anyLong(), any(), anyInt()))
                .thenReturn(List.of());

        searchService.search("bob", "查询", 42L, 10);

        verify(documentChunkMapper).search(anyString(), eq(2L), eq(42L), any(), eq(10));
    }

    /**
     * 指定相似度阈值：minScore 应原样传递给 Mapper。
     */
    @Test
    void search_withMinScore_shouldPassThreshold() {
        SysUser user = new SysUser();
        user.setId(3L);
        user.setUsername("carol");
        when(sysUserMapper.selectOne(org.mockito.ArgumentMatchers.any())).thenReturn(user);
        when(embeddingService.embed(anyString())).thenReturn(new float[]{0.5f});
        when(documentChunkMapper.search(anyString(), anyLong(), any(), any(), anyInt()))
                .thenReturn(List.of());

        searchService.search("carol", "查询", null, 5, 0.35);

        verify(documentChunkMapper).search(anyString(), eq(3L), isNull(), eq(0.35), eq(5));
    }
}
