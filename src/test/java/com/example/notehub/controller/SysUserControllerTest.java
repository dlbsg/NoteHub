package com.example.notehub.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.SysUserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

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
 * <p>测试用户名统一带 test_automation_ 前缀，每个测试结束后
 * 在 @AfterEach 里统一清理，避免污染数据库。</p>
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

    @AfterEach
    void cleanUp() {
        //删除本测试创建的所有测试用户（username 以 test_automation_ 开头的行），避免污染数据库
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
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("成功"))
                .andExpect(jsonPath("$.data").isArray())
                //$..password 表示在整个响应 JSON 的任何位置递归查找 password 字段，都应不存在
                .andExpect(jsonPath("$..password").doesNotExist());
    }

    /**
     * POST /api/users 成功：HTTP 200 + code 200 + 自定义 message"用户创建成功"
     */
    @Test
    void addUser_shouldReturnSuccessWithCustomMessage() throws Exception {
        String username = TEST_USERNAME_PREFIX + System.currentTimeMillis();

        mockMvc.perform(post("/api/users")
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
        String username = TEST_USERNAME_PREFIX + System.currentTimeMillis();

        //第一次创建：应成功
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson(username)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        //第二次用相同用户名创建：应返回 409 + code 1001
        mockMvc.perform(post("/api/users")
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
        //用户名只有 2 位（要求 3-20），密码只有 4 位（要求 6-20）
        String body = "{\"username\":\"ab\",\"password\":\"1234\"}";

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("参数错误"))
                .andExpect(jsonPath("$.data.username").value("用户名长度必须在3到20位之间"))
                .andExpect(jsonPath("$.data.password").value("密码长度必须在6到20位之间"));
    }
}
