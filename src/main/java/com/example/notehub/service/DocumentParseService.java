package com.example.notehub.service;

import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import com.example.notehub.entity.KnowledgeDocument;
import com.example.notehub.mapper.KnowledgeDocumentMapper;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 文档解析服务：读取上传的文档文件，提取纯文本内容。
 *
 * <p>按文件类型分发解析逻辑：
 * <ul>
 *   <li>txt / md / csv / html：Java 原生按 UTF-8 读取文本</li>
 *   <li>pdf：Apache PDFBox 提取文本</li>
 *   <li>docx：Apache POI (XWPF) 提取段落文本</li>
 *   <li>xlsx：Apache POI (XSSF) 提取单元格文本</li>
 * </ul>
 *
 * <p>解析成功后把全文写入 knowledge_document.content，status 置 SUCCESS；
 * 解析失败则 status 置 FAILED，并记录 error_message。</p>
 */
@Service
public class DocumentParseService {

    private static final Logger log = LoggerFactory.getLogger(DocumentParseService.class);

    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final FileStorageService fileStorageService;
    private final DocumentChunkService documentChunkService;

    public DocumentParseService(KnowledgeDocumentMapper knowledgeDocumentMapper,
                                FileStorageService fileStorageService,
                                DocumentChunkService documentChunkService) {
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.fileStorageService = fileStorageService;
        this.documentChunkService = documentChunkService;
    }

    /**
     * 解析指定文档，并把结果写入数据库。
     *
     * <p>流程：读取文件 → 按类型提取文本 → 更新 content + status；
     * 解析成功后自动切片，切片数量回写到 chunk_count。</p>
     *
     * @param doc 待解析的文档实体（须含 id、fileType、fileUrl）
     */
    public void parse(KnowledgeDocument doc) {
        try {
            Path path = fileStorageService.resolve(doc.getFileUrl());
            String content = extractText(path, doc.getFileType());

            doc.setContent(content);
            doc.setStatus("SUCCESS");
            doc.setErrorMessage(null);
        } catch (Exception e) {
            // 解析失败：记录状态和错误信息，不中断流程
            log.warn("文档解析失败，docId={}, fileType={}, 原因={}",
                    doc.getId(), doc.getFileType(), e.getMessage());
            doc.setStatus("FAILED");
            doc.setErrorMessage(truncate(e.getMessage()));
        }
        knowledgeDocumentMapper.updateById(doc);

        // 解析成功后自动切片
        if ("SUCCESS".equals(doc.getStatus())) {
            documentChunkService.chunk(doc);
        }
    }

    /**
     * 按文件类型分发解析，返回提取的纯文本。
     */
    private String extractText(Path path, String fileType) throws IOException {
        String type = fileType == null ? "" : fileType.toLowerCase();
        return switch (type) {
            case "txt", "md", "csv", "html" -> extractPlainText(path);
            case "pdf" -> extractPdf(path);
            case "docx" -> extractDocx(path);
            case "xlsx" -> extractXlsx(path);
            default -> throw new BusinessException(ErrorCode.FILE_TYPE_NOT_SUPPORTED);
        };
    }

    /**
     * 提取纯文本（txt/md/csv/html）：按 UTF-8 读取整个文件。
     */
    private String extractPlainText(Path path) throws IOException {
        return Files.readString(path, StandardCharsets.UTF_8);
    }

    /**
     * 提取 PDF 文本。
     */
    private String extractPdf(Path path) throws IOException {
        try (PDDocument document = Loader.loadPDF(path.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        }
    }

    /**
     * 提取 docx 文本（按段落，段间换行）。
     */
    private String extractDocx(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path);
             XWPFDocument document = new XWPFDocument(in)) {
            List<XWPFParagraph> paragraphs = document.getParagraphs();
            return paragraphs.stream()
                    .map(XWPFParagraph::getText)
                    .collect(Collectors.joining("\n"));
        }
    }

    /**
     * 提取 xlsx 文本（逐行逐列，单元格用制表符分隔，行间换行）。
     */
    private String extractXlsx(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path);
             XSSFWorkbook workbook = new XSSFWorkbook(in)) {
            StringBuilder sb = new StringBuilder();
            workbook.forEach(sheet -> {
                sheet.forEach(row -> {
                    StringBuilder line = new StringBuilder();
                    row.forEach(cell -> {
                        if (line.length() > 0) {
                            line.append('\t');
                        }
                        line.append(cell.toString());
                    });
                    sb.append(line).append('\n');
                });
            });
            return sb.toString();
        }
    }

    /**
     * 截断错误信息，避免过长内容写入数据库。
     */
    private String truncate(String message) {
        if (message == null) {
            return "未知错误";
        }
        int max = 500;
        return message.length() > max ? message.substring(0, max) : message;
    }
}
