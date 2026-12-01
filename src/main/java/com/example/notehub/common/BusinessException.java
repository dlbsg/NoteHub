package com.example.notehub.common;

/**
 * 业务异常
 *
 * <p>当业务规则不满足时（例如用户名重复、用户不存在），
 * Service 层抛出这个异常，并携带对应的 {@link ErrorCode}。</p>
 *
 * <p>继承 RuntimeException 的原因：
 * 业务异常属于"运行时才能发现的问题"，不强制调用方用 try-catch 包裹，
 * 让它自然向上传递，交给统一的异常处理器（后续阶段实现）处理。</p>
 */
public class BusinessException extends RuntimeException {

    /**
     * 对应的业务错误码
     */
    private final ErrorCode errorCode;

    /**
     * @param errorCode 业务错误码，异常提示信息从错误码中获取
     */
    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    /**
     * @param errorCode 业务错误码
     * @param detail    补充说明，会拼接在错误码信息后面
     */
    public BusinessException(ErrorCode errorCode, String detail) {
        super(errorCode.getMessage() + "：" + detail);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
