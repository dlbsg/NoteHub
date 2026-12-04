package com.example.notehub.controller;

import com.example.notehub.common.Result;
import com.example.notehub.dto.KnowledgeBaseCreateDTO;
import com.example.notehub.dto.KnowledgeBaseUpdateDTO;
import com.example.notehub.service.KnowledgeBaseService;
import com.example.notehub.vo.KnowledgeBaseVO;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识库接口。
 *
 * <p>所有接口都需要登录（SecurityConfig 中默认 require authenticated）。
 * 通过 SecurityContextHolder 拿到当前登录用户名，再由 Service 层做用户隔离。</p>
 */
@RestController
@RequestMapping("/api/knowledge-bases")
public class KnowledgeBaseController {

    private final KnowledgeBaseService knowledgeBaseService;

    public KnowledgeBaseController(KnowledgeBaseService knowledgeBaseService) {
        this.knowledgeBaseService = knowledgeBaseService;
    }

    /**
     * 创建知识库
     */
    @PostMapping
    public Result<KnowledgeBaseVO> create(@Valid @RequestBody KnowledgeBaseCreateDTO dto) {
        String username = currentUsername();
        return Result.ok(knowledgeBaseService.create(username, dto));
    }

    /**
     * 查询当前用户的知识库列表
     */
    @GetMapping
    public Result<List<KnowledgeBaseVO>> list() {
        String username = currentUsername();
        return Result.ok(knowledgeBaseService.list(username));
    }

    /**
     * 查询单个知识库详情
     */
    @GetMapping("/{id}")
    public Result<KnowledgeBaseVO> getById(@PathVariable Long id) {
        String username = currentUsername();
        return Result.ok(knowledgeBaseService.getById(username, id));
    }

    /**
     * 修改知识库
     */
    @PutMapping("/{id}")
    public Result<KnowledgeBaseVO> update(@PathVariable Long id,
                                          @Valid @RequestBody KnowledgeBaseUpdateDTO dto) {
        String username = currentUsername();
        return Result.ok(knowledgeBaseService.update(username, id, dto));
    }

    /**
     * 删除知识库（软删除）
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        String username = currentUsername();
        knowledgeBaseService.delete(username, id);
        return Result.ok("删除成功", null);
    }

    /**
     * 从 Spring Security 上下文中获取当前登录用户名。
     */
    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication.getName();
    }
}
