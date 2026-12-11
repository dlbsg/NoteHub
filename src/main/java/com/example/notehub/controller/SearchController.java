package com.example.notehub.controller;

import com.example.notehub.common.Result;
import com.example.notehub.dto.SearchDTO;
import com.example.notehub.service.SearchService;
import com.example.notehub.vo.SearchResultVO;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 语义检索接口。
 *
 * <p>输入一段查询文本，向量化后通过 pgvector 余弦相似度检索最相关的文档切片。
 * 检索范围限定在当前用户拥有的文档，可选按知识库过滤。需登录。</p>
 */
@RestController
@RequestMapping("/api")
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    /**
     * 语义检索
     *
     * @param dto 查询参数（query 必填，knowledgeBaseId/topK/minScore 可选）
     * @return 命中切片列表，按相似度降序
     */
    @PostMapping("/search")
    public Result<List<SearchResultVO>> search(@Valid @RequestBody SearchDTO dto) {
        String username = currentUsername();
        int topK = dto.getTopK() == null ? 5 : dto.getTopK();
        // 未指定阈值时用服务端配置的默认值；指定则用请求值（含显式 0.0）
        if (dto.getMinScore() == null) {
            return Result.ok(searchService.search(username, dto.getQuery(),
                    dto.getKnowledgeBaseId(), topK));
        }
        return Result.ok(searchService.search(username, dto.getQuery(),
                dto.getKnowledgeBaseId(), topK, dto.getMinScore()));
    }

    /**
     * 从 Spring Security 上下文中获取当前登录用户名。
     */
    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication.getName();
    }
}
