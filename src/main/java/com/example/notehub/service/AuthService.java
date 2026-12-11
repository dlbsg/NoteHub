package com.example.notehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import com.example.notehub.dto.LoginDTO;
import com.example.notehub.dto.RegisterDTO;
import com.example.notehub.entity.SysRole;
import com.example.notehub.entity.SysUser;
import com.example.notehub.entity.SysUserRole;
import com.example.notehub.mapper.SysRoleMapper;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.mapper.SysUserRoleMapper;
import com.example.notehub.security.JwtUtil;
import com.example.notehub.vo.LoginVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;

/**
 * 认证服务：处理用户注册和登录。
 */
@Service
public class AuthService {

    private final SysUserMapper sysUserMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;

    public AuthService(SysUserMapper sysUserMapper,
                       SysRoleMapper sysRoleMapper,
                       SysUserRoleMapper sysUserRoleMapper,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtUtil jwtUtil) {
        this.sysUserMapper = sysUserMapper;
        this.sysRoleMapper = sysRoleMapper;
        this.sysUserRoleMapper = sysUserRoleMapper;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
    }

    /**
     * 用户注册。
     *
     * <p>流程：校验用户名唯一 → BCrypt 加密密码 → 插入用户表。
     * 数据库唯一约束兜底并发场景下的重复用户名。</p>
     */
    public void register(RegisterDTO dto) {
        // 先查重，给用户更友好的提示
        QueryWrapper<SysUser> wrapper = new QueryWrapper<>();
        wrapper.eq("username", dto.getUsername());
        if (sysUserMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }

        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        // 密码绝不落明文，用 BCrypt 加密
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(dto.getNickname());
        user.setEmail(dto.getEmail());
        user.setCreatedAt(OffsetDateTime.now());

        try {
            sysUserMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 并发兜底：数据库唯一约束拒绝重复用户名
            throw new BusinessException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }

        // 注册用户自动分配「普通用户」角色，使其获得 ROLE_USER 权限
        assignDefaultRole(user.getId());
    }

    /**
     * 给新注册用户分配默认的 user 角色。
     *
     * <p>角色编码 user 在 init_roles.sql 中定义。若角色缺失则抛异常，
     * 避免静默创建出没有任何角色的用户。</p>
     */
    private void assignDefaultRole(Long userId) {
        QueryWrapper<SysRole> roleWrapper = new QueryWrapper<>();
        roleWrapper.eq("role_code", "user");
        SysRole userRole = sysRoleMapper.selectOne(roleWrapper);
        if (userRole == null) {
            throw new BusinessException(ErrorCode.ROLE_NOT_FOUND);
        }

        SysUserRole userRoleRecord = new SysUserRole();
        userRoleRecord.setUserId(userId);
        userRoleRecord.setRoleId(userRole.getId());
        userRoleRecord.setCreatedAt(OffsetDateTime.now());
        sysUserRoleMapper.insert(userRoleRecord);
    }

    /**
     * 用户登录。
     *
     * <p>流程：交给 AuthenticationManager 校验用户名密码 → 成功后签发 JWT → 返回 Token 和用户信息。
     * 密码错误时 AuthenticationManager 抛 BadCredentialsException，统一转成业务异常。</p>
     */
    public LoginVO login(LoginDTO dto) {
        try {
            // 委托 Spring Security 校验用户名和密码
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(dto.getUsername(), dto.getPassword())
            );
            // 校验通过后，查询用户完整信息用于返回
            QueryWrapper<SysUser> wrapper = new QueryWrapper<>();
            wrapper.eq("username", dto.getUsername());
            SysUser user = sysUserMapper.selectOne(wrapper);

            LoginVO vo = new LoginVO();
            vo.setToken(jwtUtil.generateToken(user.getId(), user.getUsername()));
            vo.setUserId(user.getId());
            vo.setUsername(user.getUsername());
            vo.setNickname(user.getNickname());
            vo.setEmail(user.getEmail());
            return vo;
        } catch (BadCredentialsException e) {
            // 用户名或密码错误
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
    }
}
