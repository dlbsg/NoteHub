package com.example.notehub.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 全局异常处理器
 *
 * <p>@RestControllerAdvice 是 Spring 提供的"全局异常拦截器"：
 * 任何 Controller 抛出的异常都会先落到这里，被转换成统一的 Result 格式，
 * Controller 里从此不需要写 try-catch。</p>
 *
 * <p>本类处理三类异常：
 * 1. BusinessException：业务异常（如用户名已存在），按 ErrorCode 的 HTTP 状态返回；
 * 2. MethodArgumentNotValidException：@Valid 参数校验失败，把每个字段的错误信息放进 data；
 * 3. Exception：未知系统异常兜底——完整堆栈记录到服务端日志，响应只给固定文案，
 *    绝不向前端暴露异常 message、SQL、堆栈等内部信息。</p>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 业务异常
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusinessException(BusinessException e) {
        ErrorCode errorCode = e.getErrorCode();
        //业务异常属于可预期的失败，用 warn 级别记录即可，无需打印堆栈
        log.warn("业务异常：code={}, message={}", errorCode.getCode(), e.getMessage());

        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(Result.fail(errorCode));
    }

    /**
     * 参数校验异常（@Valid 校验失败时由 Spring 抛出）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Map<String, String>>> handleValidException(MethodArgumentNotValidException e) {

        //收集每个字段的错误信息：key 是字段名，value 是错误提示
        //putIfAbsent 保证同一个字段有多条错误时，只保留第一条
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(fieldError -> fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage()));

        //code/message 用统一错误码，字段级错误信息放 data，前端可逐字段提示
        Result<Map<String, String>> result = Result.fail(ErrorCode.PARAM_ERROR);
        result.setData(fieldErrors);

        return ResponseEntity
                .status(ErrorCode.PARAM_ERROR.getHttpStatus())
                .body(result);
    }

    /**
     * 方法级权限不足（@PreAuthorize 校验失败时抛出）。
     *
     * <p>注意：@PreAuthorize 是在 Controller 方法调用前由 AOP 拦截抛出的异常，
     * 不会经过 Spring Security 的 AccessDeniedHandler，而是直接冒泡到 Controller 层，
     * 因此必须在这里单独处理，否则会被兜底成 500。</p>
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Result<Void>> handleAccessDenied(AccessDeniedException e) {
        log.warn("权限不足：{}", e.getMessage());
        return ResponseEntity
                .status(ErrorCode.FORBIDDEN.getHttpStatus())
                .body(Result.fail(ErrorCode.FORBIDDEN));
    }

    /**
     * 未知系统异常兜底
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleException(Exception e) {
        //完整堆栈记录在服务端日志，方便开发者排查问题
        log.error("系统异常：", e);

        //响应固定文案，不带 e.getMessage()：
        //未知异常的 message 可能包含 SQL 语句、表名、连接串等内部信息，不能暴露给前端
        return ResponseEntity
                .status(ErrorCode.SYSTEM_ERROR.getHttpStatus())
                .body(Result.fail(ErrorCode.SYSTEM_ERROR));
    }
}
