package com.example.notehub.vo;

import lombok.Data;

/**
 * 登录成功返回 VO：包含 JWT Token 和用户基本信息。
 */
@Data
public class LoginVO {

    /**
     * JWT Token，后续请求放在 Authorization: Bearer <token> 里
     */
    private String token;

    /**
     * 用户 ID
     */
    private Long userId;

    /**
     * 用户名
     */
    private String username;

    /**
     * 昵称
     */
    private String nickname;

    /**
     * 邮箱
     */
    private String email;
}
