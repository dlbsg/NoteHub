package com.example.notehub.common;

import lombok.Data;

/**
 * 统一响应结构
 *
 * <p>项目所有接口的响应都包在这个"信封"里：
 * code 是业务码（200 成功，其余见 ErrorCode），
 * message 是提示信息（可直接展示给用户），
 * data 是真正的业务数据（具体类型由泛型 T 决定）。</p>
 *
 * <p>关于泛型 T：T 是 data 字段类型的占位符，由使用处决定。
 * 例如用户列表接口返回 Result&lt;List&lt;SysUserVO&gt;&gt;（T 是用户列表），
 * 新增用户接口返回 Result&lt;Void&gt;（没有数据，data 为 null）。
 * 用泛型而不是 Object，是为了让编译器帮我们检查类型，避免装错数据。</p>
 *
 * <p>推荐通过静态工厂方法创建实例，一行搞定，不用手动 new 和 set。</p>
 */
@Data
public class Result<T> {

    /**
     * 业务码：200 表示成功，其他为各类错误码（见 ErrorCode）
     */
    private int code;

    /**
     * 提示信息
     */
    private String message;

    /**
     * 数据载荷：具体类型由泛型 T 决定，无数据时为 null
     */
    private T data;

    /**
     * 成功（无数据）：{"code":200, "message":"成功", "data":null}
     */
    public static <T> Result<T> ok() {
        return ok(ErrorCode.SUCCESS.getMessage(), null);
    }

    /**
     * 成功（带数据）
     *
     * @param data 业务数据，例如用户列表
     */
    public static <T> Result<T> ok(T data) {
        return ok(ErrorCode.SUCCESS.getMessage(), data);
    }

    /**
     * 成功（自定义提示信息 + 可选数据）
     *
     * @param message 自定义提示，例如"用户创建成功"
     * @param data    业务数据，无数据传 null
     */
    public static <T> Result<T> ok(String message, T data) {
        Result<T> result = new Result<>();
        result.setCode(ErrorCode.SUCCESS.getCode());
        result.setMessage(message);
        result.setData(data);
        return result;
    }

    /**
     * 失败（按错误码），data 为 null
     *
     * @param errorCode 业务错误码
     */
    public static <T> Result<T> fail(ErrorCode errorCode) {
        Result<T> result = new Result<>();
        result.setCode(errorCode.getCode());
        result.setMessage(errorCode.getMessage());
        result.setData(null);
        return result;
    }
}
