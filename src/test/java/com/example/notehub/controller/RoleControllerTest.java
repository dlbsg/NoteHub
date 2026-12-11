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
import java.util.ArrayList;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 角色权限集成测试：验证 RBAC 权限控制生效。
 *
 * <p>覆盖：
 * 1. 管理员可访问角色管理接口；
 * 2. 普通用户访问角色接口被拒（403）；
 * 3. 普通用户访问用户管理接口被拒（403）；
 * 4. 分配角色后立即生效（普通用户获得 admin 角色后可访问）。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class RoleControllerTest {

    private static final String PREFIX = "role_";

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

    private final List<Long> createdUserIds = new ArrayList<>();
    private String adminToken;
    private String userToken;
    private Long normalUserId;
    private Long adminRoleId;
    private Long userRoleId;

    @BeforeEach
    void setUp() {
        adminRoleId = ensureRole("admin", "管理员");
        userRoleId = ensureRole("user", "普通用户");

        // 管理员账号
        Long adminId = createUser("admin");
        assign(adminId, adminRoleId);
        adminToken = jwtUtil.generateToken(adminId, findUsername(adminId));

        // 普通用户账号
        normalUserId = createUser("user");
        assign(normalUserId, userRoleId);
        userToken = jwtUtil.generateToken(normalUserId, findUsername(normalUserId));
    }

    @AfterEach
    void cleanUp() {
        for (Long userId : createdUserIds) {
            QueryWrapper<SysUserRole> wrapper = new QueryWrapper<>();
            wrapper.eq("user_id", userId);
            sysUserRoleMapper.delete(wrapper);
            sysUserMapper.deleteById(userId);
        }
    }

    /** 管理员可查询角色列表 */
    @Test
    void adminCanListRoles() throws Exception {
        mockMvc.perform(get("/api/roles").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray());
    }

    /** 普通用户访问角色列表被拒 403 */
    @Test
    void normalUserCannotListRoles() throws Exception {
        mockMvc.perform(get("/api/roles").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1005));
    }

    /** 普通用户访问用户管理接口被拒 403 */
    @Test
    void normalUserCannotAccessUserManagement() throws Exception {
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1005));
    }

    /** 无 Token 访问角色接口：401 */
    @Test
    void noTokenCannotAccessRoles() throws Exception {
        mockMvc.perform(get("/api/roles"))
                .andExpect(status().isUnauthorized());
    }

    /** 管理员创建角色成功 */
    @Test
    void adminCanCreateRole() throws Exception {
        String code = "test_role_" + System.currentTimeMillis();
        String body = "{\"roleName\":\"测试角色\",\"roleCode\":\"" + code + "\",\"description\":\"临时\"}";
        mockMvc.perform(post("/api/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.roleCode").value(code));

        // 清理这个临时角色
        QueryWrapper<SysRole> wrapper = new QueryWrapper<>();
        wrapper.eq("role_code", code);
        sysRoleMapper.delete(wrapper);
    }

    /** 给普通用户分配 admin 角色后，立即能访问管理员接口 */
    @Test
    void assignAdminRole_thenAccessGranted() throws Exception {
        // 分配前：被拒
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // 管理员通过接口给该用户分配 admin 角色
        String body = "{\"userId\":" + normalUserId + ",\"roleId\":" + adminRoleId + "}";
        mockMvc.perform(post("/api/roles/assign")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 分配后：原 Token 立即生效（权限每请求从 DB 加载）
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    /** 删除内置角色被拒 */
    @Test
    void cannotDeleteBuiltinRole() throws Exception {
        mockMvc.perform(delete("/api/roles/" + userRoleId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1703));
    }

    // ---- 测试辅助 ----

    private Long ensureRole(String code, String name) {
        QueryWrapper<SysRole> wrapper = new QueryWrapper<>();
        wrapper.eq("role_code", code);
        SysRole role = sysRoleMapper.selectOne(wrapper);
        if (role == null) {
            role = new SysRole();
            role.setRoleCode(code);
            role.setRoleName(name);
            role.setCreatedAt(OffsetDateTime.now());
            role.setUpdatedAt(OffsetDateTime.now());
            sysRoleMapper.insert(role);
        }
        return role.getId();
    }

    private Long createUser(String suffix) {
        SysUser user = new SysUser();
        String username = PREFIX + suffix + System.currentTimeMillis();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("test123456"));
        user.setNickname("角色测试");
        sysUserMapper.insert(user);
        createdUserIds.add(user.getId());
        return user.getId();
    }

    private String findUsername(Long userId) {
        return sysUserMapper.selectById(userId).getUsername();
    }

    private void assign(Long userId, Long roleId) {
        SysUserRole record = new SysUserRole();
        record.setUserId(userId);
        record.setRoleId(roleId);
        record.setCreatedAt(OffsetDateTime.now());
        sysUserRoleMapper.insert(record);
    }
}
