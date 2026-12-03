package com.example.notehub.security;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.entity.SysRole;
import com.example.notehub.entity.SysUser;
import com.example.notehub.entity.SysUserRole;
import com.example.notehub.mapper.SysRoleMapper;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.mapper.SysUserRoleMapper;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 自定义用户加载服务：告诉 Spring Security 如何按用户名查找用户及其角色。
 *
 * <p>loadUserByUsername 的流程：
 * 1. 查 sys_user 得到用户；
 * 2. 查 sys_user_role 得到该用户的角色 ID 列表；
 * 3. 查 sys_role 得到角色编码；
 * 4. 把角色编码转成 Spring Security 的权限项 "ROLE_xxx"；
 * 5. 包装成 UserDetails 返回。</p>
 *
 * <p>Spring Security 约定：角色权限以 "ROLE_" 前缀表示，
 * 这样 @PreAuthorize("hasRole('ADMIN')") 才能匹配到。</p>
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final SysUserMapper sysUserMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysRoleMapper sysRoleMapper;

    public CustomUserDetailsService(SysUserMapper sysUserMapper,
                                    SysUserRoleMapper sysUserRoleMapper,
                                    SysRoleMapper sysRoleMapper) {
        this.sysUserMapper = sysUserMapper;
        this.sysUserRoleMapper = sysUserRoleMapper;
        this.sysRoleMapper = sysRoleMapper;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        QueryWrapper<SysUser> userWrapper = new QueryWrapper<>();
        userWrapper.eq("username", username);
        SysUser user = sysUserMapper.selectOne(userWrapper);

        if (user == null) {
            throw new UsernameNotFoundException("用户不存在：" + username);
        }

        // 查询该用户的角色列表
        List<String> roles = loadRoles(user.getId());

        return new User(
                user.getUsername(),
                user.getPassword(),
                roles.stream()
                        // 角色编码统一转大写：Spring Security 的 hasRole('ADMIN') 匹配的是 ROLE_ADMIN
                        .map(role -> new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()))
                        .collect(Collectors.toList())
        );
    }

    /**
     * 根据用户 ID 查询角色编码列表（如 ["admin"]）。
     */
    private List<String> loadRoles(Long userId) {
        QueryWrapper<SysUserRole> userRoleWrapper = new QueryWrapper<>();
        userRoleWrapper.eq("user_id", userId);
        List<SysUserRole> userRoles = sysUserRoleMapper.selectList(userRoleWrapper);

        if (userRoles.isEmpty()) {
            return List.of();
        }

        List<Long> roleIds = userRoles.stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());

        QueryWrapper<SysRole> roleWrapper = new QueryWrapper<>();
        roleWrapper.in("id", roleIds);
        return sysRoleMapper.selectList(roleWrapper).stream()
                .map(SysRole::getRoleCode)
                .collect(Collectors.toList());
    }
}
