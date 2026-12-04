package com.example.notehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import com.example.notehub.entity.KnowledgeBase;
import com.example.notehub.entity.KnowledgeDocument;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.KnowledgeBaseMapper;
import com.example.notehub.mapper.KnowledgeDocumentMapper;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.vo.KnowledgeDocumentVO;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 知识库文档业务服务。
 *
 * <p>核心业务规则：
 * <ul>
 *   <li><b>用户隔离</b>：文档只能由上传者本人查询/删除，且只能上传到自己的知识库。</li>
 *   <li><b>软删除</b>：删除只置 deleted=1，列表默认过滤已删除。</li>
 *   <li><b>上传即落库</b>：文件保存成功后写入文档记录，status 置 PENDING（待解析），
 *       本阶段不触发解析。</li>
 * </ul>
 */
@Service
public class KnowledgeDocumentService {

    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final SysUserMapper sysUserMapper;
    private final FileStorageService fileStorageService;
    private final DocumentParseService documentParseService;
    private final DocumentChunkService documentChunkService;

    public KnowledgeDocumentService(KnowledgeDocumentMapper knowledgeDocumentMapper,
                                    KnowledgeBaseMapper knowledgeBaseMapper,
                                    SysUserMapper sysUserMapper,
                                    FileStorageService fileStorageService,
                                    DocumentParseService documentParseService,
                                    DocumentChunkService documentChunkService) {
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.knowledgeBaseMapper = knowledgeBaseMapper;
        this.sysUserMapper = sysUserMapper;
        this.fileStorageService = fileStorageService;
        this.documentParseService = documentParseService;
        this.documentChunkService = documentChunkService;
    }

    /**
     * 上传文档到指定知识库。
     *
     * @param username 当前登录用户名
     * @param knowledgeBaseId 目标知识库 ID
     * @param file    上传的文件
     * @param title   文档标题（可选，不传则取文件名去掉扩展名）
     * @return 上传后的文档 VO
     */
    public KnowledgeDocumentVO upload(String username, Long knowledgeBaseId,
                                      MultipartFile file, String title) {
        // 1. 校验知识库存在且属于当前用户
        KnowledgeBase kb = getOwnedKnowledgeBase(username, knowledgeBaseId);
        Long userId = kb.getUserId();

        // 2. 保存文件（内部完成类型/大小校验），得到相对路径
        String relativePath = fileStorageService.store(file);

        // 3. 组装文档记录
        String originalFilename = file.getOriginalFilename();
        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setKnowledgeBaseId(knowledgeBaseId);
        doc.setUserId(userId);
        doc.setTitle(resolveTitle(title, originalFilename));
        doc.setFileName(originalFilename);
        doc.setFileType(extractExtension(originalFilename));
        doc.setFileSize(file.getSize());
        doc.setFileUrl(relativePath);
        doc.setStatus("PENDING");
        doc.setChunkCount(0);
        doc.setDeleted(0);
        doc.setCreatedAt(OffsetDateTime.now());
        doc.setUpdatedAt(OffsetDateTime.now());

        knowledgeDocumentMapper.insert(doc);

        // 落库后立即同步解析：提取全文写入 content，更新 status 为 SUCCESS/FAILED
        documentParseService.parse(doc);

        // 解析后重新查询，返回最新状态
        KnowledgeDocument latest = knowledgeDocumentMapper.selectById(doc.getId());
        return toVO(latest, false);
    }

    /**
     * 查询某知识库下的文档列表（仅未删除的，不含 content 全文）。
     */
    public List<KnowledgeDocumentVO> listByKnowledgeBase(String username, Long knowledgeBaseId) {
        // 校验知识库归属（越权则抛异常）
        getOwnedKnowledgeBase(username, knowledgeBaseId);

        QueryWrapper<KnowledgeDocument> wrapper = new QueryWrapper<>();
        wrapper.select("id", "knowledge_base_id", "user_id", "title", "file_name",
                        "file_type", "file_size", "status", "chunk_count", "created_at", "updated_at")
               .eq("knowledge_base_id", knowledgeBaseId)
               .eq("deleted", 0)
               .orderByDesc("created_at");

        List<KnowledgeDocument> list = knowledgeDocumentMapper.selectList(wrapper);
        List<KnowledgeDocumentVO> result = new ArrayList<>();
        for (KnowledgeDocument doc : list) {
            result.add(toVO(doc, false));
        }
        return result;
    }

    /**
     * 查询单个文档详情（含 content，只能查自己的、未删除的）。
     */
    public KnowledgeDocumentVO getById(String username, Long id) {
        KnowledgeDocument doc = getOwnedDocument(username, id);
        return toVO(doc, true);
    }

    /**
     * 删除文档（软删除 + 删除磁盘文件，只能删自己的、未删除的）。
     */
    public void delete(String username, Long id) {
        KnowledgeDocument doc = getOwnedDocument(username, id);

        doc.setDeleted(1);
        doc.setUpdatedAt(OffsetDateTime.now());
        knowledgeDocumentMapper.updateById(doc);

        // 删除磁盘上的文件
        fileStorageService.delete(doc.getFileUrl());
    }

    /**
     * 重新解析文档（只能解析自己的、未删除的）。
     *
     * <p>用于解析失败后重试，或文件内容更新后重新提取。</p>
     */
    public KnowledgeDocumentVO reparse(String username, Long id) {
        KnowledgeDocument doc = getOwnedDocument(username, id);

        doc.setStatus("PENDING");
        documentParseService.parse(doc);

        KnowledgeDocument latest = knowledgeDocumentMapper.selectById(doc.getId());
        return toVO(latest, true);
    }

    /**
     * 重新切片文档（只能切自己的、未删除的）。
     *
     * <p>用于切片规则调整后重跑，或切片数据异常时重建。</p>
     */
    public KnowledgeDocumentVO rechunk(String username, Long id) {
        KnowledgeDocument doc = getOwnedDocument(username, id);

        // 重新切片依赖已有的 content，若尚未解析则先解析
        if (doc.getContent() == null || doc.getContent().isBlank()) {
            doc.setStatus("PENDING");
            documentParseService.parse(doc);
            doc = knowledgeDocumentMapper.selectById(doc.getId());
        } else {
            documentChunkService.chunk(doc);
        }

        KnowledgeDocument latest = knowledgeDocumentMapper.selectById(doc.getId());
        return toVO(latest, true);
    }

    /**
     * 根据用户名解析用户 ID。
     */
    private Long resolveUserId(String username) {
        QueryWrapper<SysUser> wrapper = new QueryWrapper<>();
        wrapper.eq("username", username);
        SysUser user = sysUserMapper.selectOne(wrapper);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return user.getId();
    }

    /**
     * 获取当前用户名下、未删除的知识库；否则抛异常。
     */
    private KnowledgeBase getOwnedKnowledgeBase(String username, Long knowledgeBaseId) {
        Long userId = resolveUserId(username);

        QueryWrapper<KnowledgeBase> wrapper = new QueryWrapper<>();
        wrapper.eq("id", knowledgeBaseId)
               .eq("user_id", userId)
               .eq("deleted", 0);
        KnowledgeBase kb = knowledgeBaseMapper.selectOne(wrapper);
        if (kb == null) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_FORBIDDEN);
        }
        return kb;
    }

    /**
     * 获取当前用户名下、未删除的文档；否则抛异常。
     */
    private KnowledgeDocument getOwnedDocument(String username, Long id) {
        Long userId = resolveUserId(username);

        QueryWrapper<KnowledgeDocument> wrapper = new QueryWrapper<>();
        wrapper.eq("id", id)
               .eq("user_id", userId)
               .eq("deleted", 0);
        KnowledgeDocument doc = knowledgeDocumentMapper.selectOne(wrapper);
        if (doc == null) {
            throw new BusinessException(ErrorCode.DOCUMENT_FORBIDDEN);
        }
        return doc;
    }

    /**
     * 解析标题：用户传了用用户的，否则取文件名去掉扩展名。
     */
    private String resolveTitle(String title, String originalFilename) {
        if (title != null && !title.isBlank()) {
            return title;
        }
        if (originalFilename == null || !originalFilename.contains(".")) {
            return originalFilename;
        }
        return originalFilename.substring(0, originalFilename.lastIndexOf('.'));
    }

    /**
     * 从文件名提取小写扩展名（不含点）。
     */
    private String extractExtension(String originalFilename) {
        if (originalFilename == null || !originalFilename.contains(".")) {
            return "";
        }
        return originalFilename.substring(originalFilename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * 实体转 VO。includeContent 控制是否带全文（列表场景不带）。
     */
    private KnowledgeDocumentVO toVO(KnowledgeDocument doc, boolean includeContent) {
        KnowledgeDocumentVO vo = new KnowledgeDocumentVO();
        vo.setId(doc.getId());
        vo.setKnowledgeBaseId(doc.getKnowledgeBaseId());
        vo.setUserId(doc.getUserId());
        vo.setTitle(doc.getTitle());
        vo.setFileName(doc.getFileName());
        vo.setFileType(doc.getFileType());
        vo.setFileSize(doc.getFileSize());
        vo.setStatus(doc.getStatus());
        vo.setChunkCount(doc.getChunkCount());
        if (includeContent) {
            vo.setContent(doc.getContent());
        }
        vo.setCreatedAt(doc.getCreatedAt());
        vo.setUpdatedAt(doc.getUpdatedAt());
        return vo;
    }
}
