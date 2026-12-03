package com.example.notehub.controller;

import com.example.notehub.common.Result;
import com.example.notehub.dto.ChangePasswordDTO;
import com.example.notehub.dto.ChangeUsernameDTO;
import com.example.notehub.dto.UpdateProfileDTO;
import com.example.notehub.service.SysUserService;
import com.example.notehub.vo.SysUserVO;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 当前登录用户接口。
 *
 * <p>这两个接口需要登录后才能访问（SecurityConfig 中默认 require authenticated）。
 * 通过 SecurityContextHolder 拿到当前登录用户名。</p>
 */
@RestController
@RequestMapping("/api/users")
public class CurrentUserController {

    private final SysUserService sysUserService;

    public CurrentUserController(SysUserService sysUserService) {
        this.sysUserService = sysUserService;
    }

    /**
     * 查询当前登录用户信息
     */
    @GetMapping("/me")
    public Result<SysUserVO> getCurrentUser() {
        String username = currentUsername();
        return Result.ok(sysUserService.getUserVOByUsername(username));
    }

    /**
     * 修改当前登录用户个人信息（昵称、邮箱）
     */
    @PutMapping("/me")
    public Result<SysUserVO> updateCurrentUser(@Valid @RequestBody UpdateProfileDTO dto) {
        String username = currentUsername();
        return Result.ok(sysUserService.updateProfile(username, dto));
    }

    /**
     * 修改当前登录用户密码（需验证旧密码）
     */
    @PutMapping("/me/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordDTO dto) {
        String username = currentUsername();
        sysUserService.changePassword(username, dto);
        return Result.ok("密码修改成功", null);
    }

    /**
     * 修改当前登录用户名
     */
    @PutMapping("/me/username")
    public Result<SysUserVO> changeUsername(@Valid @RequestBody ChangeUsernameDTO dto) {
        String username = currentUsername();
        return Result.ok(sysUserService.changeUsername(username, dto));
    }

    /**
     * 从 Spring Security 上下文中获取当前登录用户名。
     */
    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication.getName();
    }
}
