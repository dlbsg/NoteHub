package com.example.notehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import com.example.notehub.dto.AssignRoleDTO;
import com.example.notehub.dto.RoleCreateDTO;
import com.example.notehub.entity.SysRole;
import com.example.notehub.entity.SysUser;
import com.example.notehub.entity.SysUserRole;
import com.example.notehub.mapper.SysRoleMapper;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.mapper.SysUserRoleMapper;
import com.example.notehub.vo.RoleVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 角色管理服务：角色 CRUD + 用户角色分配。
 *
 * <p>所有方法都是管理员操作，权限由 Controller 层的 @PreAuthorize("hasRole('ADMIN')") 控制。</p>
 */
@Service
public class SysRoleService {

    /**
     * 内置角色编码，不允许删除（避免把系统搞到没人能管理）。
     */
    private static final Set<String> BUILTIN_ROLES = Set.of("admin", "user");

    private final SysRoleMapper sysRoleMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysUserMapper sysUserMapper;

    public SysRoleService(SysRoleMapper sysRoleMapper,
                          SysUserRoleMapper sysUserRoleMapper,
                          SysUserMapper sysUserMapper) {
        this.sysRoleMapper = sysRoleMapper;
        this.sysUserRoleMapper = sysUserRoleMapper;
        this.sysUserMapper = sysUserMapper;
    }

    /** 查询全部角色 */
    public List<RoleVO> listRoles() {
        return sysRoleMapper.selectList(null).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    /** 查询某个用户已分配的角色 */
    public List<RoleVO> listRolesByUser(Long userId) {
        QueryWrapper<SysUserRole> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId);
        List<Long> roleIds = sysUserRoleMapper.selectList(wrapper).stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            return List.of();
        }
        return sysRoleMapper.selectBatchIds(roleIds).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    /** 创建角色 */
    public RoleVO createRole(RoleCreateDTO dto) {
        SysRole role = new SysRole();
        role.setRoleName(dto.getRoleName());
        role.setRoleCode(dto.getRoleCode());
        role.setDescription(dto.getDescription());
        role.setCreatedAt(OffsetDateTime.now());
        role.setUpdatedAt(OffsetDateTime.now());
        try {
            sysRoleMapper.insert(role);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.ROLE_IN_USE, "角色编码已存在");
        }
        return toVO(role);
    }

    /** 删除角色：内置角色不可删、已分配的角色不可删 */
    public void deleteRole(Long roleId) {
        SysRole role = sysRoleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException(ErrorCode.ROLE_NOT_FOUND);
        }
        if (BUILTIN_ROLES.contains(role.getRoleCode())) {
            throw new BusinessException(ErrorCode.ROLE_BUILTIN);
        }
        QueryWrapper<SysUserRole> wrapper = new QueryWrapper<>();
        wrapper.eq("role_id", roleId);
        if (sysUserRoleMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ErrorCode.ROLE_IN_USE);
        }
        sysRoleMapper.deleteById(roleId);
    }

    /** 给用户分配角色（幂等：已分配则直接返回） */
    @Transactional
    public void assignRole(AssignRoleDTO dto) {
        // 校验用户和角色都存在
        if (sysUserMapper.selectById(dto.getUserId()) == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        if (sysRoleMapper.selectById(dto.getRoleId()) == null) {
            throw new BusinessException(ErrorCode.ROLE_NOT_FOUND);
        }

        QueryWrapper<SysUserRole> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", dto.getUserId()).eq("role_id", dto.getRoleId());
        if (sysUserRoleMapper.selectCount(wrapper) > 0) {
            return; // 已分配，幂等返回
        }

        SysUserRole record = new SysUserRole();
        record.setUserId(dto.getUserId());
        record.setRoleId(dto.getRoleId());
        record.setCreatedAt(OffsetDateTime.now());
        sysUserRoleMapper.insert(record);
    }

    /** 取消用户的某个角色 */
    public void removeRole(AssignRoleDTO dto) {
        QueryWrapper<SysUserRole> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", dto.getUserId()).eq("role_id", dto.getRoleId());
        sysUserRoleMapper.delete(wrapper);
    }

    private RoleVO toVO(SysRole role) {
        RoleVO vo = new RoleVO();
        vo.setId(role.getId());
        vo.setRoleName(role.getRoleName());
        vo.setRoleCode(role.getRoleCode());
        vo.setDescription(role.getDescription());
        vo.setBuiltin(BUILTIN_ROLES.contains(role.getRoleCode()));
        vo.setCreatedAt(role.getCreatedAt());
        return vo;
    }
}
