package com.example.notehub.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.entity.SysRole;
import com.example.notehub.entity.SysUser;
import com.example.notehub.entity.SysUserRole;
import com.example.notehub.mapper.SysRoleMapper;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.mapper.SysUserRoleMapper;
import com.example.notehub.security.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 用户接口集成测试
 *
 * <p>使用 MockMvc 直接调用接口（不真正经过网络），但会加载完整的 Spring 上下文，
 * 因此需要数据库连接（DB_PASSWORD 环境变量）。
 * 每个测试用例同时验证 HTTP 状态码和 JSON 里的业务 code。</p>
 *
 * <p>由于引入了 JWT 鉴权，/api/users 接口需要登录且具有 ADMIN 角色才能访问。
 * 每个测试在 @BeforeEach 里创建一个测试用户、分配 admin 角色并签发 Token；
 * @AfterEach 里统一清理，避免污染数据库。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class SysUserControllerTest {

    /**
     * 测试用户名前缀，用于测试结束后识别并清理测试数据。
     * 注意：前缀要足够短——用户名校验规则是 3-20 位，
     * "ta_"(3 字符) + 13 位时间戳 = 16 位，符合限制。
     */
    private static final String TEST_USERNAME_PREFIX = "ta_";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private SysRoleMapper sysRoleMapper;

    @Autowired
    private SysUserRoleMapper sysUserRoleMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private PasswordEncoder passwordEncoder;

    /**
     * 当前测试用例使用的登录 Token 和用户信息
     */
    private String token;
    private String currentUsername;
    private Long currentUserId;

    /**
     * 每个测试前创建一个登录用户、分配 admin 角色并签发 Token
     */
    @BeforeEach
    void setUp() {
        currentUsername = TEST_USERNAME_PREFIX + System.currentTimeMillis();

        // 创建测试用户
        SysUser user = new SysUser();
        user.setUsername(currentUsername);
        user.setPassword(passwordEncoder.encode("test123456"));
        user.setNickname("测试用户");
        sysUserMapper.insert(user);
        currentUserId = user.getId();

        // 查找或创建 admin 角色（保证测试自洽，不依赖手工种子数据）
        QueryWrapper<SysRole> roleWrapper = new QueryWrapper<>();
        roleWrapper.eq("role_code", "admin");
        SysRole adminRole = sysRoleMapper.selectOne(roleWrapper);
        if (adminRole == null) {
            adminRole = new SysRole();
            adminRole.setRoleName("管理员");
            adminRole.setRoleCode("admin");
            adminRole.setCreatedAt(OffsetDateTime.now());
            adminRole.setUpdatedAt(OffsetDateTime.now());
            sysRoleMapper.insert(adminRole);
        }

        // 给测试用户分配 admin 角色
        SysUserRole userRole = new SysUserRole();
        userRole.setUserId(currentUserId);
        userRole.setRoleId(adminRole.getId());
        userRole.setCreatedAt(OffsetDateTime.now());
        sysUserRoleMapper.insert(userRole);

        token = jwtUtil.generateToken(currentUserId, currentUsername);
    }

    @AfterEach
    void cleanUp() {
        // 先删除用户-角色关联，再删除测试用户
        QueryWrapper<SysUserRole> userRoleWrapper = new QueryWrapper<>();
        userRoleWrapper.eq("user_id", currentUserId);
        sysUserRoleMapper.delete(userRoleWrapper);

        QueryWrapper<SysUser> wrapper = new QueryWrapper<>();
        wrapper.likeRight("username", TEST_USERNAME_PREFIX);
        sysUserMapper.delete(wrapper);
    }

    /**
     * 构造新增用户的请求体 JSON
     */
    private String userJson(String username) {
        return "{\"username\":\"" + username + "\","
                + "\"password\":\"test123456\","
                + "\"nickname\":\"自动化测试用户\","
                + "\"email\":\"test@example.com\"}";
    }

    /**
     * GET /api/users：HTTP 200 + code 200 + data 是数组，且任何位置都不能出现 password 字段
     */
    @Test
    void getUserList_shouldReturnUnifiedResultWithoutPassword() throws Exception {
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("成功"))
                .andExpect(jsonPath("$.data").isArray())
                // $..password 表示在整个响应 JSON 的任何位置递归查找 password 字段，都应不存在
                .andExpect(jsonPath("$..password").doesNotExist());
    }

    /**
     * POST /api/users 成功：HTTP 200 + code 200 + 自定义 message "用户创建成功"
     */
    @Test
    void addUser_shouldReturnSuccessWithCustomMessage() throws Exception {
        String username = TEST_USERNAME_PREFIX + "b" + System.currentTimeMillis();

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson(username)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("用户创建成功"))
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.nullValue()));
    }

    /**
     * POST /api/users 重复用户名：HTTP 409 + code 1001（业务码与 HTTP 状态码对齐验证）
     */
    @Test
    void addUser_duplicateUsername_shouldReturn409AndBusinessCode() throws Exception {
        String username = TEST_USERNAME_PREFIX + "c" + System.currentTimeMillis();

        // 第一次创建：应成功
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson(username)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 第二次用相同用户名创建：应返回 409 + code 1001
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson(username)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(1001))
                .andExpect(jsonPath("$.message").value("用户名已存在"))
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.nullValue()));
    }

    /**
     * POST /api/users 参数校验失败：HTTP 400 + code 400 + data 里含字段级错误信息
     */
    @Test
    void addUser_invalidParams_shouldReturn400WithFieldErrors() throws Exception {
        // 用户名只有 2 位（要求 3-20），密码只有 4 位（要求 6-20）
        String body = "{\"username\":\"ab\",\"password\":\"1234\"}";

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("参数错误"))
                .andExpect(jsonPath("$.data.username").value("用户名长度必须在3到20位之间"))
                .andExpect(jsonPath("$.data.password").value("密码长度必须在6到20位之间"));
    }

    /**
     * 未带 Token 访问受保护接口：HTTP 401 + code 1004
     */
    @Test
    void getUserList_withoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1004));
    }
}
