package com.example.notehub.common;

import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/**
 * 智谱 API 鉴权工具类。
 *
 * <p>智谱 v4 接口（embedding、chat 等）用同一个鉴权体系：
 * 如果 API Key 是 {@code id.secret} 形式，不能把原始 Key 直接当 Bearer Token 用，
 * 必须用 secret 作为 HMAC 密钥，对一段 HS256 JWT 签名后作为 Bearer Token。
 * 不含点号的 Key（部分新版 Key）则原样透传。</p>
 *
 * <p>把这段逻辑抽成工具类，是为了让 {@code EmbeddingService} 和 {@code LlmService}
 * 共用同一份实现，避免复制粘贴导致两处行为不一致。</p>
 *
 * <p>JWT 结构（智谱约定）：
 * <ul>
 *   <li>header: {@code {"alg":"HS256","sign_type":"SIGN"}}</li>
 *   <li>payload: {@code {"api_key":"<id>","exp":<毫秒>,"timestamp":<毫秒>}}</li>
 *   <li>签名: HMAC-SHA256(header.payload, secret)，全程 Base64URL 无填充</li>
 * </ul>
 * </p>
 */
public final class ZhipuAuthUtil {

    /**
     * JWT 有效期（1 小时），足够覆盖单次批量请求。
     */
    private static final long JWT_TTL_MS = 60L * 60L * 1000L;

    /**
     * 工具类不允许实例化。
     */
    private ZhipuAuthUtil() {
    }

    /**
     * 根据 API Key 构造 Bearer Token。
     *
     * @param apiKey      智谱 API Key（可能是 id.secret 或直接是 token）
     * @param objectMapper 用于序列化 JWT header/payload 的 JSON 工具
     * @return 可直接放进 Authorization 头的 token
     */
    public static String buildAuthToken(String apiKey, ObjectMapper objectMapper) {
        if (apiKey == null || apiKey.isBlank()) {
            return "";
        }

        int dot = apiKey.indexOf('.');
        if (dot < 0) {
            return apiKey;
        }

        String id = apiKey.substring(0, dot);
        String secret = apiKey.substring(dot + 1);
        if (id.isBlank() || secret.isBlank()) {
            return apiKey;
        }

        long now = System.currentTimeMillis();
        try {
            String headerJson = objectMapper.writeValueAsString(
                    Map.of("alg", "HS256", "sign_type", "SIGN"));
            String payloadJson = objectMapper.writeValueAsString(
                    Map.of("api_key", id, "exp", now + JWT_TTL_MS, "timestamp", now));

            Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
            String header = encoder.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8));
            String payload = encoder.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
            String signingInput = header + "." + payload;

            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String signature = encoder.encodeToString(
                    mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));

            return signingInput + "." + signature;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.EMBEDDING_FAILED, "JWT 签名失败：" + e.getMessage());
        }
    }
}
