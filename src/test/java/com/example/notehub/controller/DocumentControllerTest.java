package com.example.notehub.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.entity.DocumentChunk;
import com.example.notehub.entity.KnowledgeBase;
import com.example.notehub.entity.KnowledgeDocument;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.DocumentChunkMapper;
import com.example.notehub.mapper.KnowledgeBaseMapper;
import com.example.notehub.mapper.KnowledgeDocumentMapper;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.security.JwtUtil;
import com.example.notehub.service.EmbeddingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 知识库文档接口集成测试：上传、列表、详情、删除、用户隔离（越权）。
 *
 * <p>测试用户名统一带 doc_ 前缀，存储目录使用临时目录（避免污染项目），
 * 测试结束后清理数据库和临时文件。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "notehub.storage.root=./build/test-uploads",
        "notehub.storage.max-file-size=1048576"
})
class DocumentControllerTest {

    private static final String TEST_PREFIX = "doc_";
    private static final String STORAGE_ROOT = "./build/test-uploads";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private KnowledgeBaseMapper knowledgeBaseMapper;

    @Autowired
    private KnowledgeDocumentMapper knowledgeDocumentMapper;

    @Autowired
    private DocumentChunkMapper documentChunkMapper;

    /**
     * mock 掉向量化服务：测试环境无智谱 API Key，避免真实网络调用。
     * 让向量化立即返回固定长度的向量，上传/切片流程可正常走完。
     */
    @MockitoBean
    private EmbeddingService embeddingService;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String username;
    private String token;
    private Long userId;
    private Long knowledgeBaseId;

    @BeforeEach
    void setUp() {
        username = TEST_PREFIX + System.currentTimeMillis();
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("test123456"));
        sysUserMapper.insert(user);
        userId = user.getId();
        token = jwtUtil.generateToken(userId, username);

        // 创建一个属于当前用户的知识库
        KnowledgeBase kb = new KnowledgeBase();
        kb.setUserId(userId);
        kb.setName("文档测试库");
        kb.setDocumentCount(0);
        kb.setStatus(1);
        kb.setDeleted(0);
        knowledgeBaseMapper.insert(kb);
        knowledgeBaseId = kb.getId();

        // mock 向量化：返回固定 1024 维向量，避免真实调用智谱 API
        Mockito.when(embeddingService.embed(Mockito.anyString()))
                .thenReturn(new float[1024]);
        Mockito.when(embeddingService.embedBatch(Mockito.anyList()))
                .thenAnswer(inv -> {
                    List<?> texts = inv.getArgument(0);
                    List<float[]> vectors = new java.util.ArrayList<>();
                    for (int i = 0; i < texts.size(); i++) {
                        vectors.add(new float[1024]);
                    }
                    return vectors;
                });
    }

    @AfterEach
    void cleanUp() throws Exception {
        // 先查该用户的所有文档 id，删除其切片（document_chunk 外键指向 knowledge_document）
        QueryWrapper<KnowledgeDocument> userDocWrapper = new QueryWrapper<>();
        userDocWrapper.eq("user_id", userId).select("id");
        List<KnowledgeDocument> userDocs = knowledgeDocumentMapper.selectList(userDocWrapper);
        if (!userDocs.isEmpty()) {
            List<Long> docIds = userDocs.stream().map(KnowledgeDocument::getId).toList();
            QueryWrapper<DocumentChunk> chunkWrapper = new QueryWrapper<>();
            chunkWrapper.in("document_id", docIds);
            documentChunkMapper.delete(chunkWrapper);
        }

        // 再删文档，再删知识库，最后删用户（遵守外键约束）
        QueryWrapper<KnowledgeDocument> docWrapper = new QueryWrapper<>();
        docWrapper.eq("user_id", userId);
        knowledgeDocumentMapper.delete(docWrapper);

        QueryWrapper<KnowledgeBase> kbWrapper = new QueryWrapper<>();
        kbWrapper.eq("user_id", userId);
        knowledgeBaseMapper.delete(kbWrapper);

        QueryWrapper<SysUser> userWrapper = new QueryWrapper<>();
        userWrapper.likeRight("username", TEST_PREFIX);
        sysUserMapper.delete(userWrapper);

        // 清理临时存储目录
        Path root = Paths.get(STORAGE_ROOT).toAbsolutePath();
        if (Files.exists(root)) {
            Files.walk(root)
                    .sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (Exception ignored) {
                        }
                    });
        }
    }

    /**
     * 上传文档成功：返回文档信息，status 为 SUCCESS（上传后自动解析成功）
     */
    @Test
    void upload_shouldSucceed() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "测试文档.txt", "text/plain", "这是文档内容".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.fileName").value("测试文档.txt"))
                .andExpect(jsonPath("$.data.fileType").value("txt"))
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));
    }

    /**
     * 上传文档：自定义标题生效
     */
    @Test
    void upload_withCustomTitle_shouldUseTitle() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "原始.txt", "text/plain", "内容".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .param("title", "自定义标题")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("自定义标题"));
    }

    /**
     * 上传文档：空文件，返回 400 + code 1301
     */
    @Test
    void upload_emptyFile_shouldReturn400() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "空.txt", "text/plain", new byte[0]);

        mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1301));
    }

    /**
     * 上传文档：不支持的文件类型，返回 400 + code 1302
     */
    @Test
    void upload_unsupportedType_shouldReturn400() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "恶意.exe", "application/octet-stream", "内容".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1302));
    }

    /**
     * 上传文档：文件过大（测试配置上限 1MB），返回 400 + code 1303
     */
    @Test
    void upload_tooLarge_shouldReturn400() throws Exception {
        byte[] big = new byte[1024 * 1024 + 1]; // 1MB + 1 字节，超过测试配置上限
        MockMultipartFile file = new MockMultipartFile(
                "file", "大文件.txt", "text/plain", big);

        mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1303));
    }

    /**
     * 列表：返回当前知识库的文档列表
     */
    @Test
    void list_shouldReturnDocuments() throws Exception {
        // 先上传一个文档
        MockMultipartFile file = new MockMultipartFile(
                "file", "列表文档.txt", "text/plain", "内容".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].fileName").value("列表文档.txt"));
    }

    /**
     * 详情：返回指定文档
     */
    @Test
    void getById_shouldReturnDocument() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "详情文档.txt", "text/plain", "详情内容".getBytes(StandardCharsets.UTF_8));
        String resp = mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // 从上传响应里提取文档 id（简单方式：查库拿最新一条）
        QueryWrapper<KnowledgeDocument> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId).orderByDesc("id").last("LIMIT 1");
        KnowledgeDocument doc = knowledgeDocumentMapper.selectOne(wrapper);

        mockMvc.perform(get("/api/documents/" + doc.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fileName").value("详情文档.txt"));
    }

    /**
     * 删除：软删除后，列表不再返回该文档
     */
    @Test
    void delete_shouldSoftDelete() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "待删除.txt", "text/plain", "内容".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        QueryWrapper<KnowledgeDocument> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId).orderByDesc("id").last("LIMIT 1");
        KnowledgeDocument doc = knowledgeDocumentMapper.selectOne(wrapper);

        mockMvc.perform(delete("/api/documents/" + doc.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 删除后列表为空
        mockMvc.perform(get("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    /**
     * 越权：用户 A 访问用户 B 的文档，返回 403
     */
    @Test
    void getOtherUserDocument_shouldReturn403() throws Exception {
        // 创建另一个用户及其文档
        String otherUsername = TEST_PREFIX + "other_" + System.currentTimeMillis();
        SysUser other = new SysUser();
        other.setUsername(otherUsername);
        other.setPassword(passwordEncoder.encode("test123456"));
        sysUserMapper.insert(other);

        KnowledgeBase otherKb = new KnowledgeBase();
        otherKb.setUserId(other.getId());
        otherKb.setName("别人的库");
        otherKb.setDocumentCount(0);
        otherKb.setStatus(1);
        otherKb.setDeleted(0);
        knowledgeBaseMapper.insert(otherKb);

        KnowledgeDocument otherDoc = new KnowledgeDocument();
        otherDoc.setKnowledgeBaseId(otherKb.getId());
        otherDoc.setUserId(other.getId());
        otherDoc.setTitle("别人的文档");
        otherDoc.setFileName("别人的文档.txt");
        otherDoc.setFileType("txt");
        otherDoc.setFileSize(10L);
        otherDoc.setStatus("PENDING");
        otherDoc.setChunkCount(0);
        otherDoc.setDeleted(0);
        knowledgeDocumentMapper.insert(otherDoc);

        try {
            mockMvc.perform(get("/api/documents/" + otherDoc.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1202));
        } finally {
            QueryWrapper<KnowledgeDocument> docWrapper = new QueryWrapper<>();
            docWrapper.eq("id", otherDoc.getId());
            knowledgeDocumentMapper.delete(docWrapper);

            QueryWrapper<KnowledgeBase> kbWrapper = new QueryWrapper<>();
            kbWrapper.eq("id", otherKb.getId());
            knowledgeBaseMapper.delete(kbWrapper);

            QueryWrapper<SysUser> userWrapper = new QueryWrapper<>();
            userWrapper.eq("username", otherUsername);
            sysUserMapper.delete(userWrapper);
        }
    }

    /**
     * 上传 txt 后自动解析：详情接口返回提取出的全文 content
     */
    @Test
    void upload_txt_shouldExtractContent() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "内容文档.txt", "text/plain", "这是文档的正文内容".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));

        // 查最新文档，验证 content 已被提取
        QueryWrapper<KnowledgeDocument> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId).orderByDesc("id").last("LIMIT 1");
        KnowledgeDocument doc = knowledgeDocumentMapper.selectOne(wrapper);

        mockMvc.perform(get("/api/documents/" + doc.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("这是文档的正文内容"));
    }

    /**
     * 重新解析接口：手动触发后返回最新状态
     */
    @Test
    void reparse_shouldSucceed() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "重解析.txt", "text/plain", "重解析内容".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        QueryWrapper<KnowledgeDocument> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId).orderByDesc("id").last("LIMIT 1");
        KnowledgeDocument doc = knowledgeDocumentMapper.selectOne(wrapper);

        mockMvc.perform(post("/api/documents/" + doc.getId() + "/parse")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));
    }

    /**
     * 越权：用户 A 无法重新解析用户 B 的文档，返回 403
     */
    @Test
    void reparse_otherUserDocument_shouldReturn403() throws Exception {
        String otherUsername = TEST_PREFIX + "other2_" + System.currentTimeMillis();
        SysUser other = new SysUser();
        other.setUsername(otherUsername);
        other.setPassword(passwordEncoder.encode("test123456"));
        sysUserMapper.insert(other);

        KnowledgeBase otherKb = new KnowledgeBase();
        otherKb.setUserId(other.getId());
        otherKb.setName("别人的库2");
        otherKb.setDocumentCount(0);
        otherKb.setStatus(1);
        otherKb.setDeleted(0);
        knowledgeBaseMapper.insert(otherKb);

        KnowledgeDocument otherDoc = new KnowledgeDocument();
        otherDoc.setKnowledgeBaseId(otherKb.getId());
        otherDoc.setUserId(other.getId());
        otherDoc.setTitle("别人的文档2");
        otherDoc.setFileName("b.txt");
        otherDoc.setFileType("txt");
        otherDoc.setFileSize(10L);
        otherDoc.setStatus("PENDING");
        otherDoc.setChunkCount(0);
        otherDoc.setDeleted(0);
        knowledgeDocumentMapper.insert(otherDoc);

        try {
            mockMvc.perform(post("/api/documents/" + otherDoc.getId() + "/parse")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1202));
        } finally {
            QueryWrapper<KnowledgeDocument> docWrapper = new QueryWrapper<>();
            docWrapper.eq("id", otherDoc.getId());
            knowledgeDocumentMapper.delete(docWrapper);

            QueryWrapper<KnowledgeBase> kbWrapper = new QueryWrapper<>();
            kbWrapper.eq("id", otherKb.getId());
            knowledgeBaseMapper.delete(kbWrapper);

            QueryWrapper<SysUser> userWrapper = new QueryWrapper<>();
            userWrapper.eq("username", otherUsername);
            sysUserMapper.delete(userWrapper);
        }
    }

    /**
     * 上传长文本后自动切片：产生多个切片，chunk_count 被回写
     */
    @Test
    void upload_longText_shouldAutoChunk() throws Exception {
        // 构造 1500 字长文本（超过 500 切片大小，应切成多段）
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1500; i++) {
            sb.append("字");
        }
        MockMultipartFile file = new MockMultipartFile(
                "file", "长文.txt", "text/plain", sb.toString().getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.chunkCount").value(4));

        // 查数据库确认切片记录存在
        QueryWrapper<KnowledgeDocument> docWrapper = new QueryWrapper<>();
        docWrapper.eq("user_id", userId).orderByDesc("id").last("LIMIT 1");
        KnowledgeDocument doc = knowledgeDocumentMapper.selectOne(docWrapper);

        QueryWrapper<DocumentChunk> chunkWrapper = new QueryWrapper<>();
        chunkWrapper.eq("document_id", doc.getId()).orderByAsc("chunk_index");
        List<DocumentChunk> chunks = documentChunkMapper.selectList(chunkWrapper);
        org.junit.jupiter.api.Assertions.assertEquals(4, chunks.size(), "应产生 4 个切片");
    }

    /**
     * 重新切片接口：手动触发后返回最新 chunk_count
     */
    @Test
    void rechunk_shouldSucceed() throws Exception {
        // 先上传一个短文档（1 个切片）
        MockMultipartFile file = new MockMultipartFile(
                "file", "重切片.txt", "text/plain", "短内容".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/knowledge-bases/" + knowledgeBaseId + "/documents")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        QueryWrapper<KnowledgeDocument> docWrapper = new QueryWrapper<>();
        docWrapper.eq("user_id", userId).orderByDesc("id").last("LIMIT 1");
        KnowledgeDocument doc = knowledgeDocumentMapper.selectOne(docWrapper);

        mockMvc.perform(post("/api/documents/" + doc.getId() + "/chunk")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.chunkCount").value(1));
    }
}
