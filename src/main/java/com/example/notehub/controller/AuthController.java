package com.example.notehub.controller;

import com.example.notehub.common.Result;
import com.example.notehub.dto.LoginDTO;
import com.example.notehub.dto.RegisterDTO;
import com.example.notehub.service.AuthService;
import com.example.notehub.vo.LoginVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：注册和登录。
 *
 * <p>这两个接口是公开接口（无需登录），已在 SecurityConfig 中配置 permitAll。</p>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 用户注册
     */
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterDTO dto) {
        authService.register(dto);
        return Result.ok("注册成功", null);
    }

    /**
     * 用户登录，成功返回 JWT Token 和用户信息
     */
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.ok(authService.login(dto));
    }
}
