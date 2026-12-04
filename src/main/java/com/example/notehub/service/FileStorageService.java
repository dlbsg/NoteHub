package com.example.notehub.service;

import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 文件存储服务：负责把上传的文件保存到本地磁盘，并提供删除能力。
 *
 * <p>设计要点：
 * <ul>
 *   <li><b>本地磁盘存储</b>：文件保存在配置的根目录下，用 UUID 重命名避免冲突与路径穿越。</li>
 *   <li><b>类型白名单</b>：只允许指定的扩展名（txt/md/pdf/doc/docx/xls/xlsx/csv/html），
 *       依据扩展名校验，不信任可伪造的 Content-Type。</li>
 *   <li><b>大小限制</b>：超过配置上限（默认 20MB）拒绝上传。</li>
 * </ul>
 */
@Service
public class FileStorageService {

    /**
     * 允许上传的文件扩展名白名单（小写）。
     */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "txt", "md", "pdf", "doc", "docx", "xls", "xlsx", "csv", "html"
    );

    /**
     * 存储根目录（从配置注入，默认 ./uploads）。
     */
    @Value("${notehub.storage.root}")
    private String storageRoot;

    /**
     * 单文件大小上限（字节，从配置注入，默认 20MB）。
     */
    @Value("${notehub.storage.max-file-size}")
    private long maxFileSize;

    /**
     * 校验并保存上传文件。
     *
     * <p>流程：校验类型 → 校验大小 → 创建存储目录 → 生成 UUID 文件名写入磁盘。
     * 返回保存后的相对路径（相对存储根目录），用于写入数据库 file_url。</p>
     *
     * @param file 上传的文件
     * @return 保存后的相对路径，如 "2026/12/uuid.txt"
     */
    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.FILE_EMPTY);
        }

        // 1. 校验扩展名
        String extension = extractExtension(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BusinessException(ErrorCode.FILE_TYPE_NOT_SUPPORTED);
        }

        // 2. 校验大小
        if (file.getSize() > maxFileSize) {
            throw new BusinessException(ErrorCode.FILE_TOO_LARGE);
        }

        // 3. 生成存储路径：按年月分目录 + UUID 重命名，避免单目录文件过多和文件名冲突
        String relativePath = buildRelativePath(extension);
        Path targetPath = resolveAbsolutePath(relativePath);

        try {
            // 确保父目录存在
            Files.createDirectories(targetPath.getParent());
            // 写入文件
            file.transferTo(targetPath);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.FILE_STORE_FAILED);
        }

        return relativePath;
    }

    /**
     * 删除已存储的文件（按相对路径）。
     *
     * <p>文件不存在时静默忽略（幂等），不抛异常。</p>
     */
    public void delete(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolveAbsolutePath(relativePath));
        } catch (IOException ignored) {
            // 删除失败不影响主流程（例如文件已被手动清理）
        }
    }

    /**
     * 读取已存储的文件，返回其绝对路径（供解析器等读取内容）。
     *
     * <p>文件不存在时抛出业务异常。</p>
     */
    public Path resolve(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND);
        }
        Path path = resolveAbsolutePath(relativePath);
        if (!Files.exists(path)) {
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND);
        }
        return path;
    }

    /**
     * 从文件名提取小写扩展名（不含点）；无扩展名返回空字符串。
     */
    private String extractExtension(String originalFilename) {
        if (originalFilename == null || !originalFilename.contains(".")) {
            return "";
        }
        String ext = originalFilename.substring(originalFilename.lastIndexOf('.') + 1);
        return ext.toLowerCase(Locale.ROOT);
    }

    /**
     * 生成相对路径：{年}/{月}/{uuid}.{ext}
     */
    private String buildRelativePath(String extension) {
        java.time.LocalDate now = java.time.LocalDate.now();
        String dir = now.getYear() + "/" + now.getMonthValue();
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        return dir + "/" + filename;
    }

    /**
     * 把相对路径解析成绝对路径（基于存储根目录）。
     */
    private Path resolveAbsolutePath(String relativePath) {
        return Paths.get(storageRoot).resolve(relativePath).normalize().toAbsolutePath();
    }
}
