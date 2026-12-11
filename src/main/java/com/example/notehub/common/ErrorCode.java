package com.example.notehub.common;

import org.springframework.http.HttpStatus;

/**
 * 业务错误码枚举
 *
 * <p>统一管理项目中所有业务错误码和提示信息，避免把错误文案散落在各个 Service 里。
 * 前端可以通过 code 字段做判断，message 字段直接展示给用户。</p>
 *
 * <p>每个错误码都带一个对应的 HTTP 状态码（httpStatus）：
 * 业务码给前端做精确分支判断，HTTP 状态码让浏览器、网关、监控工具也能识别错误类别，
 * 两者各司其职。例如"用户名已存在"业务码是 1001，HTTP 状态是 409 Conflict。</p>
 */
public enum ErrorCode {

    /**
     * 成功
     */
    SUCCESS(200, "成功", HttpStatus.OK),

    /**
     * 参数错误
     */
    PARAM_ERROR(400, "参数错误", HttpStatus.BAD_REQUEST),

    /**
     * 用户名已存在（业务错误码从 1001 开始编号，与 HTTP 状态码区分开）
     */
    USERNAME_ALREADY_EXISTS(1001, "用户名已存在", HttpStatus.CONFLICT),

    /**
     * 用户不存在
     */
    USER_NOT_FOUND(1002, "用户不存在", HttpStatus.NOT_FOUND),

    /**
     * 用户名或密码错误
     */
    LOGIN_FAILED(1003, "用户名或密码错误", HttpStatus.UNAUTHORIZED),

    /**
     * 未登录或登录已过期
     */
    UNAUTHORIZED(1004, "未登录或登录已过期", HttpStatus.UNAUTHORIZED),

    /**
     * 无权限访问
     */
    FORBIDDEN(1005, "无权限访问", HttpStatus.FORBIDDEN),

    /**
     * 原密码错误
     */
    OLD_PASSWORD_INCORRECT(1006, "原密码错误", HttpStatus.BAD_REQUEST),

    /**
     * 知识库不存在
     */
    KNOWLEDGE_BASE_NOT_FOUND(1101, "知识库不存在", HttpStatus.NOT_FOUND),

    /**
     * 无权访问该知识库（不属于当前用户）
     */
    KNOWLEDGE_BASE_FORBIDDEN(1102, "无权访问该知识库", HttpStatus.FORBIDDEN),

    /**
     * 文档不存在
     */
    DOCUMENT_NOT_FOUND(1201, "文档不存在", HttpStatus.NOT_FOUND),

    /**
     * 无权访问该文档（不属于当前用户）
     */
    DOCUMENT_FORBIDDEN(1202, "无权访问该文档", HttpStatus.FORBIDDEN),

    /**
     * 上传文件为空
     */
    FILE_EMPTY(1301, "上传文件不能为空", HttpStatus.BAD_REQUEST),

    /**
     * 文件类型不支持
     */
    FILE_TYPE_NOT_SUPPORTED(1302, "不支持的文件类型", HttpStatus.BAD_REQUEST),

    /**
     * 文件过大
     */
    FILE_TOO_LARGE(1303, "文件大小超出限制", HttpStatus.BAD_REQUEST),

    /**
     * 文件保存失败
     */
    FILE_STORE_FAILED(1304, "文件保存失败", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * 向量化服务未配置（缺少 API Key）
     */
    EMBEDDING_NOT_CONFIGURED(1401, "向量化服务未配置", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * 向量化调用失败
     */
    EMBEDDING_FAILED(1402, "向量化失败", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * 对话大模型未配置（缺少 API Key）
     */
    LLM_NOT_CONFIGURED(1501, "对话服务未配置", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * 对话大模型调用失败
     */
    LLM_FAILED(1502, "对话服务调用失败", HttpStatus.INTERNAL_SERVER_ERROR),

    /**
     * 会话不存在
     */
    CHAT_SESSION_NOT_FOUND(1601, "会话不存在", HttpStatus.NOT_FOUND),

    /**
     * 无权访问该会话（不属于当前用户）
     */
    CHAT_SESSION_FORBIDDEN(1602, "无权访问该会话", HttpStatus.FORBIDDEN),

    /**
     * 角色不存在
     */
    ROLE_NOT_FOUND(1701, "角色不存在", HttpStatus.NOT_FOUND),

    /**
     * 角色已被使用，不能删除
     */
    ROLE_IN_USE(1702, "该角色已分配给用户，不能删除", HttpStatus.BAD_REQUEST),

    /**
     * 不能删除内置角色
     */
    ROLE_BUILTIN(1703, "内置角色不能删除", HttpStatus.BAD_REQUEST),

    /**
     * 服务器内部错误
     */
    SYSTEM_ERROR(500, "服务器内部错误", HttpStatus.INTERNAL_SERVER_ERROR);

    /**
     * 错误码数字
     */
    private final int code;

    /**
     * 错误提示信息
     */
    private final String message;

    /**
     * 对应的 HTTP 状态码
     */
    private final HttpStatus httpStatus;

    ErrorCode(int code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}
