package com.example.notehub.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.entity.KnowledgeBase;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.KnowledgeBaseMapper;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.security.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 知识库接口集成测试：创建、列表、详情、修改、软删除、用户隔离（越权）。
 *
 * <p>测试用户名统一带 kb_ 前缀，测试结束后清理。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class KnowledgeBaseControllerTest {

    private static final String TEST_PREFIX = "kb_";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private KnowledgeBaseMapper knowledgeBaseMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String username;
    private String token;
    private Long userId;

    @BeforeEach
    void setUp() {
        username = TEST_PREFIX + System.currentTimeMillis();
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("test123456"));
        sysUserMapper.insert(user);
        userId = user.getId();
        token = jwtUtil.generateToken(userId, username);
    }

    @AfterEach
    void cleanUp() {
        // 先删知识库，再删用户（knowledge_base 有指向 sys_user 的外键约束）
        QueryWrapper<KnowledgeBase> kbWrapper = new QueryWrapper<>();
        kbWrapper.eq("user_id", userId);
        knowledgeBaseMapper.delete(kbWrapper);

        QueryWrapper<SysUser> userWrapper = new QueryWrapper<>();
        userWrapper.likeRight("username", TEST_PREFIX);
        sysUserMapper.delete(userWrapper);
    }

    /**
     * 创建知识库成功
     */
    @Test
    void create_shouldSucceed() throws Exception {
        String body = "{\"name\":\"测试知识库\",\"description\":\"我的第一个知识库\"}";
        mockMvc.perform(post("/api/knowledge-bases")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("测试知识库"))
                .andExpect(jsonPath("$.data.documentCount").value(0));
    }

    /**
     * 创建知识库：名称为空，返回 400 参数校验错误
     */
    @Test
    void create_blankName_shouldReturn400() throws Exception {
        String body = "{\"name\":\"\"}";
        mockMvc.perform(post("/api/knowledge-bases")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    /**
     * 列表：返回当前用户创建的知识库
     */
    @Test
    void list_shouldReturnOwnKnowledgeBases() throws Exception {
        // 先创建一个
        KnowledgeBase kb = new KnowledgeBase();
        kb.setUserId(userId);
        kb.setName("列表测试库");
        kb.setDocumentCount(0);
        kb.setStatus(1);
        kb.setDeleted(0);
        knowledgeBaseMapper.insert(kb);

        mockMvc.perform(get("/api/knowledge-bases")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].name").value("列表测试库"));
    }

    /**
     * 详情：返回指定知识库
     */
    @Test
    void getById_shouldReturnKnowledgeBase() throws Exception {
        KnowledgeBase kb = new KnowledgeBase();
        kb.setUserId(userId);
        kb.setName("详情测试库");
        kb.setDocumentCount(0);
        kb.setStatus(1);
        kb.setDeleted(0);
        knowledgeBaseMapper.insert(kb);

        mockMvc.perform(get("/api/knowledge-bases/" + kb.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("详情测试库"));
    }

    /**
     * 修改：名称被更新
     */
    @Test
    void update_shouldUpdateKnowledgeBase() throws Exception {
        KnowledgeBase kb = new KnowledgeBase();
        kb.setUserId(userId);
        kb.setName("原始名称");
        kb.setDocumentCount(0);
        kb.setStatus(1);
        kb.setDeleted(0);
        knowledgeBaseMapper.insert(kb);

        String body = "{\"name\":\"修改后的名称\"}";
        mockMvc.perform(put("/api/knowledge-bases/" + kb.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("修改后的名称"));
    }

    /**
     * 删除：软删除后，列表不再返回该知识库
     */
    @Test
    void delete_shouldSoftDelete() throws Exception {
        KnowledgeBase kb = new KnowledgeBase();
        kb.setUserId(userId);
        kb.setName("待删除库");
        kb.setDocumentCount(0);
        kb.setStatus(1);
        kb.setDeleted(0);
        knowledgeBaseMapper.insert(kb);

        mockMvc.perform(delete("/api/knowledge-bases/" + kb.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 删除后列表应为空
        mockMvc.perform(get("/api/knowledge-bases")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    /**
     * 越权：用户 A 访问用户 B 的知识库，返回 403
     */
    @Test
    void getOtherUserKnowledgeBase_shouldReturn403() throws Exception {
        // 创建另一个用户及其知识库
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

        try {
            mockMvc.perform(get("/api/knowledge-bases/" + otherKb.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1102));
        } finally {
            // 清理越权测试创建的数据
            QueryWrapper<KnowledgeBase> kbWrapper = new QueryWrapper<>();
            kbWrapper.eq("id", otherKb.getId());
            knowledgeBaseMapper.delete(kbWrapper);

            QueryWrapper<SysUser> userWrapper = new QueryWrapper<>();
            userWrapper.eq("username", otherUsername);
            sysUserMapper.delete(userWrapper);
        }
    }
}
