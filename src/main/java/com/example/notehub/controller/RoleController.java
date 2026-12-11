package com.example.notehub.controller;

import com.example.notehub.common.Result;
import com.example.notehub.dto.AssignRoleDTO;
import com.example.notehub.dto.RoleCreateDTO;
import com.example.notehub.service.SysRoleService;
import com.example.notehub.vo.RoleVO;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 角色管理接口（仅管理员可访问）。
 *
 * <p>类级别的 @PreAuthorize 对整个 Controller 生效，
 * 普通用户访问任何角色接口都会被 Spring Security 拒绝（403）。</p>
 */
@RestController
@RequestMapping("/api/roles")
@PreAuthorize("hasRole('ADMIN')")
public class RoleController {

    private final SysRoleService sysRoleService;

    public RoleController(SysRoleService sysRoleService) {
        this.sysRoleService = sysRoleService;
    }

    /** 查询全部角色 */
    @GetMapping
    public Result<List<RoleVO>> listRoles() {
        return Result.ok(sysRoleService.listRoles());
    }

    /** 查询某个用户已分配的角色 */
    @GetMapping("/user/{userId}")
    public Result<List<RoleVO>> listUserRoles(@PathVariable Long userId) {
        return Result.ok(sysRoleService.listRolesByUser(userId));
    }

    /** 创建角色 */
    @PostMapping
    public Result<RoleVO> createRole(@Valid @RequestBody RoleCreateDTO dto) {
        return Result.ok(sysRoleService.createRole(dto));
    }

    /** 删除角色 */
    @DeleteMapping("/{id}")
    public Result<Void> deleteRole(@PathVariable Long id) {
        sysRoleService.deleteRole(id);
        return Result.ok("删除成功", null);
    }

    /** 给用户分配角色 */
    @PostMapping("/assign")
    public Result<Void> assignRole(@Valid @RequestBody AssignRoleDTO dto) {
        sysRoleService.assignRole(dto);
        return Result.ok("分配成功", null);
    }

    /** 取消用户的角色 */
    @PostMapping("/revoke")
    public Result<Void> removeRole(@Valid @RequestBody AssignRoleDTO dto) {
        sysRoleService.removeRole(dto);
        return Result.ok("取消成功", null);
    }
}
