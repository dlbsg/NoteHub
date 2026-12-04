package com.example.notehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.entity.DocumentChunk;
import com.example.notehub.entity.KnowledgeDocument;
import com.example.notehub.mapper.DocumentChunkMapper;
import com.example.notehub.mapper.KnowledgeDocumentMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 文档切片服务：把解析出的全文切成若干小片段，写入 document_chunk 表。
 *
 * <p>切片策略（按段落聚合 + 超长二次切）：
 * <ol>
 *   <li>先按换行符把全文拆成段落；</li>
 *   <li>聚合连续的小段落，直到接近切片大小（默认 500 字符）；</li>
 *   <li>单个段落超过切片大小时，按固定长度二次切，相邻片段保留重叠（默认 50 字符）。</li>
 * </ol>
 *
 * <p>切片数量回写到知识库文档的 chunk_count 字段。</p>
 */
@Service
public class DocumentChunkService {

    /**
     * 切片大小（字符数）。
     */
    private static final int CHUNK_SIZE = 500;

    /**
     * 相邻切片的重叠字符数。
     */
    private static final int OVERLAP = 50;

    /**
     * token 估算系数：1 个 token 约等于 1.5 个中文字符（粗略估算）。
     */
    private static final double TOKEN_PER_CHAR = 1.0 / 1.5;

    private final DocumentChunkMapper documentChunkMapper;
    private final KnowledgeDocumentMapper knowledgeDocumentMapper;

    public DocumentChunkService(DocumentChunkMapper documentChunkMapper,
                                KnowledgeDocumentMapper knowledgeDocumentMapper) {
        this.documentChunkMapper = documentChunkMapper;
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
    }

    /**
     * 对指定文档执行切片。
     *
     * <p>流程：删除旧切片 → 按策略切分全文 → 批量写入新切片 → 回写 chunk_count。
     * 文档 content 为空时跳过切片（chunk_count 置 0）。</p>
     *
     * @param doc 待切片的文档（须含 id、knowledgeBaseId、content）
     */
    public void chunk(KnowledgeDocument doc) {
        // 1. 删除旧切片（重新切片时避免重复）
        deleteExistingChunks(doc.getId());

        String content = doc.getContent();
        if (content == null || content.isBlank()) {
            // 无内容：chunk_count 置 0
            updateChunkCount(doc.getId(), 0);
            return;
        }

        // 2. 切分
        List<String> chunks = split(content);

        // 3. 批量写入
        int index = 0;
        for (String chunk : chunks) {
            DocumentChunk dc = new DocumentChunk();
            dc.setDocumentId(doc.getId());
            dc.setKnowledgeBaseId(doc.getKnowledgeBaseId());
            dc.setChunkIndex(index);
            dc.setContent(chunk);
            dc.setTokenCount(estimateTokenCount(chunk));
            dc.setCreatedAt(java.time.OffsetDateTime.now());
            documentChunkMapper.insert(dc);
            index++;
        }

        // 4. 回写切片数量
        updateChunkCount(doc.getId(), chunks.size());
    }

    /**
     * 核心切片算法：按段落聚合 + 超长二次切。
     */
    List<String> split(String content) {
        // 先按换行拆段落，过滤空段落
        String[] paragraphs = content.split("\\n");
        List<String> result = new ArrayList<>();

        StringBuilder buffer = new StringBuilder();
        for (String paragraph : paragraphs) {
            String trimmed = paragraph.trim();
            if (trimmed.isEmpty()) {
                continue;
            }

            // 单个段落超长：先把 buffer 里的内容落库，再对该段落二次切
            if (trimmed.length() > CHUNK_SIZE) {
                flushBuffer(buffer, result);
                result.addAll(splitLongParagraph(trimmed));
                continue;
            }

            // 累积段落，直到接近切片大小
            if (buffer.length() + trimmed.length() + 1 > CHUNK_SIZE) {
                flushBuffer(buffer, result);
            }
            if (buffer.length() > 0) {
                buffer.append('\n');
            }
            buffer.append(trimmed);
        }
        flushBuffer(buffer, result);
        return result;
    }

    /**
     * 超长段落按固定长度 + 重叠二次切。
     */
    private List<String> splitLongParagraph(String paragraph) {
        List<String> pieces = new ArrayList<>();
        int start = 0;
        while (start < paragraph.length()) {
            int end = Math.min(start + CHUNK_SIZE, paragraph.length());
            pieces.add(paragraph.substring(start, end));
            if (end >= paragraph.length()) {
                break;
            }
            // 下一段回退 OVERLAP 字符，保留语义衔接
            start = end - OVERLAP;
        }
        return pieces;
    }

    /**
     * 把累积的 buffer 内容作为一个切片加入结果并清空。
     */
    private void flushBuffer(StringBuilder buffer, List<String> result) {
        if (buffer.length() > 0) {
            result.add(buffer.toString());
            buffer.setLength(0);
        }
    }

    /**
     * 删除文档已有的切片。
     */
    private void deleteExistingChunks(Long documentId) {
        QueryWrapper<DocumentChunk> wrapper = new QueryWrapper<>();
        wrapper.eq("document_id", documentId);
        documentChunkMapper.delete(wrapper);
    }

    /**
     * 回写文档的切片数量。
     */
    private void updateChunkCount(Long documentId, int count) {
        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setId(documentId);
        doc.setChunkCount(count);
        knowledgeDocumentMapper.updateById(doc);
    }

    /**
     * 粗略估算 token 数：字符数 / 1.5（1 个 token 约 1.5 个中文字符）。
     */
    private int estimateTokenCount(String text) {
        return (int) Math.ceil(text.length() * TOKEN_PER_CHAR);
    }
}
