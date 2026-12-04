package com.example.notehub.controller;

import com.example.notehub.common.Result;
import com.example.notehub.service.KnowledgeDocumentService;
import com.example.notehub.vo.KnowledgeDocumentVO;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 知识库文档接口。
 *
 * <p>所有接口都需要登录。上传文档使用 multipart/form-data，
 * 文档通过 SecurityContextHolder 拿到当前登录用户名，再由 Service 层做用户隔离。</p>
 */
@RestController
@RequestMapping("/api")
public class DocumentController {

    private final KnowledgeDocumentService knowledgeDocumentService;

    public DocumentController(KnowledgeDocumentService knowledgeDocumentService) {
        this.knowledgeDocumentService = knowledgeDocumentService;
    }

    /**
     * 上传文档到指定知识库
     *
     * @param knowledgeBaseId 目标知识库 ID
     * @param file            上传的文件（multipart/form-data 中的 file 字段）
     * @param title           文档标题（可选，不传则取文件名）
     */
    @PostMapping("/knowledge-bases/{knowledgeBaseId}/documents")
    public Result<KnowledgeDocumentVO> upload(@PathVariable Long knowledgeBaseId,
                                              @RequestParam("file") MultipartFile file,
                                              @RequestParam(value = "title", required = false) String title) {
        String username = currentUsername();
        return Result.ok(knowledgeDocumentService.upload(username, knowledgeBaseId, file, title));
    }

    /**
     * 查询某知识库下的文档列表
     */
    @GetMapping("/knowledge-bases/{knowledgeBaseId}/documents")
    public Result<List<KnowledgeDocumentVO>> list(@PathVariable Long knowledgeBaseId) {
        String username = currentUsername();
        return Result.ok(knowledgeDocumentService.listByKnowledgeBase(username, knowledgeBaseId));
    }

    /**
     * 查询单个文档详情（含全文 content）
     */
    @GetMapping("/documents/{id}")
    public Result<KnowledgeDocumentVO> getById(@PathVariable Long id) {
        String username = currentUsername();
        return Result.ok(knowledgeDocumentService.getById(username, id));
    }

    /**
     * 删除文档（软删除 + 删除磁盘文件）
     */
    @DeleteMapping("/documents/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        String username = currentUsername();
        knowledgeDocumentService.delete(username, id);
        return Result.ok("删除成功", null);
    }

    /**
     * 重新解析文档（解析失败后重试，或文件内容更新后重新提取）
     */
    @PostMapping("/documents/{id}/parse")
    public Result<KnowledgeDocumentVO> reparse(@PathVariable Long id) {
        String username = currentUsername();
        return Result.ok(knowledgeDocumentService.reparse(username, id));
    }

    /**
     * 重新切片文档（切片规则调整后重跑，或切片数据异常时重建）
     */
    @PostMapping("/documents/{id}/chunk")
    public Result<KnowledgeDocumentVO> rechunk(@PathVariable Long id) {
        String username = currentUsername();
        return Result.ok(knowledgeDocumentService.rechunk(username, id));
    }

    /**
     * 从 Spring Security 上下文中获取当前登录用户名。
     */
    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication.getName();
    }
}
