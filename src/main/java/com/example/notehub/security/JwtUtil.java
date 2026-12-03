package com.example.notehub.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具类：负责 Token 的生成与解析。
 *
 * <p>JWT（JSON Web Token）是一种无状态的身份凭证，登录成功后服务端签发一个
 * 带签名的 Token 给前端，前端后续请求把它放在 Authorization 请求头里，
 * 服务端解析并校验签名即可确认用户身份，无需每次查询数据库或保存会话。</p>
 *
 * <p>Token 由三段组成（用 . 分隔）：Header（算法信息）、Payload（业务数据）、
 * Signature（签名）。签名用密钥生成，防止 Token 被篡改。</p>
 */
@Component
public class JwtUtil {

    /**
     * 签名密钥，从配置读取（生产环境务必通过环境变量注入，长度需足够）
     */
    @Value("${notehub.jwt.secret}")
    private String secret;

    /**
     * Token 有效期（毫秒），从配置读取
     */
    @Value("${notehub.jwt.expiration}")
    private long expiration;

    /**
     * 根据字符串密钥生成 HMAC 签名密钥。
     * HS256 要求密钥至少 256 位（32 字节）。
     */
    private SecretKey getKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 生成 Token。
     *
     * @param userId   用户 ID
     * @param username 用户名
     * @return 签发的 JWT 字符串
     */
    public String generateToken(Long userId, String username) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expiration);
        return Jwts.builder()
                .subject(username)              // 用户名作为 subject
                .claim("userId", userId)        // 用户 ID 放在自定义字段
                .issuedAt(now)                  // 签发时间
                .expiration(expiry)             // 过期时间
                .signWith(getKey())             // 用密钥签名
                .compact();
    }

    /**
     * 解析并校验 Token，返回其中的业务数据（Claims）。
     * 若 Token 非法或已过期，会抛出 JwtException，由调用方统一处理。
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(getKey())           // 校验签名
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 从 Claims 中提取用户名（subject）。
     */
    public String getUsername(Claims claims) {
        return claims.getSubject();
    }

    /**
     * 从 Claims 中提取用户 ID。
     */
    public Long getUserId(Claims claims) {
        Object userId = claims.get("userId");
        return userId == null ? null : Long.valueOf(userId.toString());
    }
}
