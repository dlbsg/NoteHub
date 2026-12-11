package com.example.notehub.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.entity.SysUser;
import com.example.notehub.entity.SysUserRole;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.mapper.SysUserRoleMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 认证接口集成测试：注册与登录。
 *
 * <p>测试用户名统一带 auth_ 前缀，测试结束后清理。
 * 注意 auth_ 前缀长度 5 + 13 位时间戳 = 18 位，符合用户名 3-20 位限制。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

    private static final String TEST_PREFIX = "auth_";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private SysUserRoleMapper sysUserRoleMapper;

    @AfterEach
    void cleanUp() {
        QueryWrapper<SysUser> wrapper = new QueryWrapper<>();
        wrapper.likeRight("username", TEST_PREFIX);
        // 先删角色关联，再删用户（外键约束）
        for (SysUser user : sysUserMapper.selectList(wrapper)) {
            QueryWrapper<SysUserRole> roleWrapper = new QueryWrapper<>();
            roleWrapper.eq("user_id", user.getId());
            sysUserRoleMapper.delete(roleWrapper);
        }
        sysUserMapper.delete(wrapper);
    }

    private String registerJson(String username, String password) {
        return "{\"username\":\"" + username + "\","
                + "\"password\":\"" + password + "\","
                + "\"nickname\":\"注册测试用户\","
                + "\"email\":\"reg@example.com\"}";
    }

    /**
     * 注册成功：HTTP 200 + code 200 + message "注册成功"
     */
    @Test
    void register_shouldReturnSuccess() throws Exception {
        String username = TEST_PREFIX + System.currentTimeMillis();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(username, "test123456")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("注册成功"));
    }

    /**
     * 注册重复用户名：HTTP 409 + code 1001
     */
    @Test
    void register_duplicateUsername_shouldReturn409() throws Exception {
        String username = TEST_PREFIX + System.currentTimeMillis();
        // 第一次注册成功
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(username, "test123456")))
                .andExpect(status().isOk());
        // 第二次同用户名注册失败
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(username, "test123456")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(1001));
    }

    /**
     * 登录成功：返回 Token 和用户信息，且不含 password
     */
    @Test
    void login_shouldReturnTokenAndUserInfo() throws Exception {
        String username = TEST_PREFIX + System.currentTimeMillis();
        // 先注册
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(username, "test123456")))
                .andExpect(status().isOk());

        // 登录
        String loginJson = "{\"username\":\"" + username + "\",\"password\":\"test123456\"}";
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.username").value(username))
                .andExpect(jsonPath("$.data.nickname").value("注册测试用户"))
                .andExpect(jsonPath("$..password").doesNotExist());
    }

    /**
     * 注册后自动分配 user 角色（可通过登录后的权限验证）
     */
    @Test
    void register_shouldAssignUserRole() throws Exception {
        String username = TEST_PREFIX + System.currentTimeMillis();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(username, "test123456")))
                .andExpect(status().isOk());

        // 查数据库确认已分配角色
        QueryWrapper<SysUser> userWrapper = new QueryWrapper<>();
        userWrapper.eq("username", username);
        SysUser user = sysUserMapper.selectOne(userWrapper);
        QueryWrapper<SysUserRole> roleWrapper = new QueryWrapper<>();
        roleWrapper.eq("user_id", user.getId());
        org.junit.jupiter.api.Assertions.assertEquals(1, sysUserRoleMapper.selectCount(roleWrapper));
    }

    /**
     * 登录密码错误：HTTP 401 + code 1003
     */
    @Test
    void login_wrongPassword_shouldReturn401() throws Exception {
        String username = TEST_PREFIX + System.currentTimeMillis();
        // 先注册
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(username, "test123456")))
                .andExpect(status().isOk());

        // 用错误密码登录
        String loginJson = "{\"username\":\"" + username + "\",\"password\":\"wrongpass\"}";
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1003));
    }
}
