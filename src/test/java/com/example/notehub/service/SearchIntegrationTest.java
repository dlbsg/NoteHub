package com.example.notehub.service;

import com.example.notehub.entity.DocumentChunk;
import com.example.notehub.entity.KnowledgeBase;
import com.example.notehub.entity.KnowledgeDocument;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.DocumentChunkMapper;
import com.example.notehub.mapper.KnowledgeBaseMapper;
import com.example.notehub.mapper.KnowledgeDocumentMapper;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.vo.SearchResultVO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 语义检索集成测试：使用真实 PostgreSQL + pgvector 执行向量检索 SQL。
 *
 * <p>EmbeddingService 用 mock 固定返回 1024 维向量，避免真实调用智谱 API；
 * 其余链路（用户解析、pgvector 余弦检索、用户隔离、知识库过滤）全部走真实数据库。
 * 事务回滚保证测试数据不落库。</p>
 */
@SpringBootTest
@Transactional
class SearchIntegrationTest {

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private KnowledgeBaseMapper knowledgeBaseMapper;

    @Autowired
    private KnowledgeDocumentMapper knowledgeDocumentMapper;

    @Autowired
    private DocumentChunkMapper documentChunkMapper;

    @Autowired
    private SearchService searchService;

    @MockitoBean
    private EmbeddingService embeddingService;

    @Test
    void search_shouldUsePgvectorAndRespectUserAndKnowledgeBaseIsolation() {
        String suffix = Long.toString(System.currentTimeMillis());
        SysUser alice = createUser("it_alice_" + suffix);
        SysUser bob = createUser("it_bob_" + suffix);

        KnowledgeBase kb1 = createKnowledgeBase(alice.getId(), "IT KB1 " + suffix);
        KnowledgeBase kb2 = createKnowledgeBase(alice.getId(), "IT KB2 " + suffix);

        createChunk(alice.getId(), kb1.getId(), "IT Doc1 " + suffix,
                "integration test chunk from knowledge base one");
        createChunk(alice.getId(), kb2.getId(), "IT Doc2 " + suffix,
                "integration test chunk from knowledge base two");

        // 查询向量与文档向量一致，余弦相似度应接近 1
        float[] vector = new float[1024];
        Arrays.fill(vector, 0.1f);
        when(embeddingService.embed(anyString())).thenReturn(vector);

        List<SearchResultVO> all = searchService.search(alice.getUsername(), "query", null, 10);
        assertEquals(2, all.size(), "应检索到当前用户的两个切片");
        assertTrue(all.stream().allMatch(r -> r.getScore() > 0.99),
                "相同向量的余弦相似度应接近 1");
        assertTrue(all.stream().anyMatch(r -> ("IT Doc1 " + suffix).equals(r.getDocumentTitle())));
        assertTrue(all.stream().anyMatch(r -> ("IT Doc2 " + suffix).equals(r.getDocumentTitle())));

        List<SearchResultVO> filtered = searchService.search(alice.getUsername(), "query", kb1.getId(), 10);
        assertEquals(1, filtered.size(), "指定知识库后应只返回该库切片");
        assertEquals("IT Doc1 " + suffix, filtered.get(0).getDocumentTitle());
        assertEquals(kb1.getId(), filtered.get(0).getKnowledgeBaseId());
        assertNotNull(filtered.get(0).getContent());

        List<SearchResultVO> bobResults = searchService.search(bob.getUsername(), "query", null, 10);
        assertFalse(bobResults.iterator().hasNext(), "其他用户不应检索到 Alice 的切片");
    }

    private SysUser createUser(String username) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword("integration-test");
        user.setCreatedAt(OffsetDateTime.now());
        sysUserMapper.insert(user);
        assertNotNull(user.getId());
        return user;
    }

    private KnowledgeBase createKnowledgeBase(Long userId, String name) {
        KnowledgeBase kb = new KnowledgeBase();
        kb.setUserId(userId);
        kb.setName(name);
        kb.setDocumentCount(0);
        kb.setStatus(1);
        kb.setDeleted(0);
        kb.setCreatedAt(OffsetDateTime.now());
        kb.setUpdatedAt(OffsetDateTime.now());
        knowledgeBaseMapper.insert(kb);
        assertNotNull(kb.getId());
        return kb;
    }

    private void createChunk(Long userId, Long kbId, String title, String content) {
        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setKnowledgeBaseId(kbId);
        doc.setUserId(userId);
        doc.setTitle(title);
        doc.setFileName("integration-test.txt");
        doc.setFileType("txt");
        doc.setFileSize(0L);
        doc.setFileUrl("integration-test.txt");
        doc.setStatus("SUCCESS");
        doc.setChunkCount(1);
        doc.setDeleted(0);
        doc.setCreatedAt(OffsetDateTime.now());
        doc.setUpdatedAt(OffsetDateTime.now());
        knowledgeDocumentMapper.insert(doc);
        assertNotNull(doc.getId());

        DocumentChunk chunk = new DocumentChunk();
        chunk.setDocumentId(doc.getId());
        chunk.setKnowledgeBaseId(kbId);
        chunk.setChunkIndex(0);
        chunk.setContent(content);
        chunk.setTokenCount(content.length());
        float[] vector = new float[1024];
        Arrays.fill(vector, 0.1f);
        chunk.setEmbedding(vector);
        chunk.setCreatedAt(OffsetDateTime.now());
        documentChunkMapper.insert(chunk);
        assertNotNull(chunk.getId());
    }
}
