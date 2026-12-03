
package com.example.notehub.controller;

import com.example.notehub.common.Result;
import com.example.notehub.dto.SysUserDTO;
import com.example.notehub.service.SysUserService;
import com.example.notehub.vo.SysUserVO;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class SysUserController {

    private final SysUserService sysUserService;

    public SysUserController(SysUserService sysUserService) {
        this.sysUserService = sysUserService;
    }

    /**
     * 查询用户列表
     */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<List<SysUserVO>> getUserList() {
        //Service 返回的数据直接包进统一响应结构，业务逻辑零改动
        return Result.ok(sysUserService.getUserList());
    }

    /**
     * 新增用户
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> addUser(
            @Valid @RequestBody SysUserDTO dto) {

        sysUserService.addUser(dto);

        //成功提示保留原文案，本次操作没有数据需要返回
        return Result.ok("用户创建成功", null);
    }

}
