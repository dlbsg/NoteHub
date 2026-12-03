package com.example.notehub.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.SysUserMapper;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 当前用户接口集成测试：查询当前用户、修改个人信息、修改密码。
 *
 * <p>测试用户名统一带 me_ 前缀，测试结束后清理。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class CurrentUserControllerTest {

    private static final String TEST_PREFIX = "me_";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String token;
    private String currentUsername;
    private Long currentUserId;

    @BeforeEach
    void setUp() {
        currentUsername = TEST_PREFIX + System.currentTimeMillis();
        SysUser user = new SysUser();
        user.setUsername(currentUsername);
        user.setPassword(passwordEncoder.encode("test123456"));
        user.setNickname("原始昵称");
        user.setEmail("orig@example.com");
        sysUserMapper.insert(user);
        currentUserId = user.getId();
        token = jwtUtil.generateToken(currentUserId, currentUsername);
    }

    @AfterEach
    void cleanUp() {
        QueryWrapper<SysUser> wrapper = new QueryWrapper<>();
        wrapper.likeRight("username", TEST_PREFIX);
        sysUserMapper.delete(wrapper);
    }

    /**
     * 查询当前用户信息：返回当前登录用户，不含 password
     */
    @Test
    void getCurrentUser_shouldReturnSelf() throws Exception {
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value(currentUsername))
                .andExpect(jsonPath("$.data.nickname").value("原始昵称"))
                .andExpect(jsonPath("$..password").doesNotExist());
    }

    /**
     * 修改当前用户个人信息：昵称和邮箱被更新
     */
    @Test
    void updateCurrentUser_shouldUpdateProfile() throws Exception {
        String body = "{\"nickname\":\"新昵称\",\"email\":\"new@example.com\"}";
        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.nickname").value("新昵称"))
                .andExpect(jsonPath("$.data.email").value("new@example.com"));
    }

    /**
     * 修改密码成功：旧密码正确，新密码生效
     */
    @Test
    void changePassword_shouldSucceed() throws Exception {
        String body = "{\"oldPassword\":\"test123456\",\"newPassword\":\"newpass789\"}";
        mockMvc.perform(put("/api/users/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("密码修改成功"));
    }

    /**
     * 修改密码失败：旧密码错误，返回 400 + code 1006
     */
    @Test
    void changePassword_wrongOldPassword_shouldReturn400() throws Exception {
        String body = "{\"oldPassword\":\"wrongold\",\"newPassword\":\"newpass789\"}";
        mockMvc.perform(put("/api/users/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1006));
    }

    /**
     * 修改用户名成功：新用户名生效
     */
    @Test
    void changeUsername_shouldSucceed() throws Exception {
        String newUsername = currentUsername + "_new";
        String body = "{\"username\":\"" + newUsername + "\"}";
        mockMvc.perform(put("/api/users/me/username")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value(newUsername));
    }

    /**
     * 修改用户名失败：新用户名已被占用，返回 409 + code 1001
     */
    @Test
    void changeUsername_conflict_shouldReturn409() throws Exception {
        // 预先插入一个占用目标用户名的用户（用户名控制在20位以内，且带 me_ 前缀以便清理）
        String occupiedUsername = "me_" + System.nanoTime();
        SysUser occupied = new SysUser();
        occupied.setUsername(occupiedUsername);
        occupied.setPassword(passwordEncoder.encode("test123456"));
        sysUserMapper.insert(occupied);

        String body = "{\"username\":\"" + occupiedUsername + "\"}";
        mockMvc.perform(put("/api/users/me/username")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(1001));
    }

    /**
     * 修改用户名失败：用户名过短，返回 400 参数校验错误
     */
    @Test
    void changeUsername_tooShort_shouldReturn400() throws Exception {
        String body = "{\"username\":\"ab\"}";
        mockMvc.perform(put("/api/users/me/username")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }
}
