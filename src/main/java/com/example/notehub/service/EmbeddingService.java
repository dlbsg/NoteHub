package com.example.notehub.service;

import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * 智谱 Embedding 向量化服务。
 *
 * <p>调用智谱 open.bigmodel.cn 的文本嵌入接口，把文本转成固定维度的浮点向量。
 * 接口兼容 OpenAI 协议，请求形如：
 * <pre>{@code
 * POST https://open.bigmodel.cn/api/paas/v4/embeddings
 * Authorization: Bearer <TOKEN>
 * {"model":"embedding-3","input":["文本1","文本2"],"dimensions":1024}
 * }</pre>
 *
 * <p>鉴权说明：智谱 {@code id.secret} 形式的 API Key 在 v4 接口上不能直接用原始 Key，
 * 需要用 secret 对 HS256 JWT 签名后作为 Bearer Token；不含点号的 Key 则按原样透传。
 *
 * <p>能力：
 * <ul>
 *   <li>单条向量化 {@link #embed(String)}；</li>
 *   <li>批量向量化 {@link #embedBatch(List)}（智谱单次最多 64 条，自动分批）；</li>
 *   <li>失败自动重试（默认 3 次，指数退避）。</li>
 * </ul>
 *
 * <p>API Key 通过环境变量 {@code ZHIPU_API_KEY} 注入，不写死在代码里。</p>
 */
@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);

    /**
     * 智谱单次请求最大条数。
     */
    private static final int MAX_BATCH_SIZE = 64;

    /**
     * 失败重试次数。
     */
    private static final int MAX_RETRY = 3;

    /**
     * 智谱 JWT 有效期（1 小时）。
     */
    private static final long JWT_TTL_MS = 60L * 60L * 1000L;

    private final String apiKey;
    private final String model;
    private final int dimensions;
    private final String baseUrl;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public EmbeddingService(@Value("${notehub.embedding.api-key:}") String apiKey,
                            @Value("${notehub.embedding.model:embedding-3}") String model,
                            @Value("${notehub.embedding.dimensions:1024}") int dimensions,
                            @Value("${notehub.embedding.base-url:https://open.bigmodel.cn/api/paas/v4}") String baseUrl,
                            ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.model = model;
        this.dimensions = dimensions;
        this.baseUrl = baseUrl;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    /**
     * 单条文本向量化。
     *
     * @param text 待向量化的文本
     * @return 浮点向量（长度等于配置的 dimensions）
     */
    public float[] embed(String text) {
        List<float[]> vectors = embedBatch(List.of(text));
        return vectors.get(0);
    }

    /**
     * 批量向量化，自动按智谱单次上限（64 条）分批。
     *
     * @param texts 待向量化的文本列表
     * @return 与输入顺序一一对应的向量列表
     */
    public List<float[]> embedBatch(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new BusinessException(ErrorCode.EMBEDDING_NOT_CONFIGURED,
                    "请先配置环境变量 ZHIPU_API_KEY");
        }

        List<float[]> result = new ArrayList<>();
        for (int i = 0; i < texts.size(); i += MAX_BATCH_SIZE) {
            List<String> batch = texts.subList(i, Math.min(i + MAX_BATCH_SIZE, texts.size()));
            result.addAll(doEmbed(batch));
        }
        return result;
    }

    /**
     * 调用一次智谱接口，把一批文本转成向量。失败重试 MAX_RETRY 次。
     */
    private List<float[]> doEmbed(List<String> batch) {
        String requestBody;
        try {
            Map<String, Object> payload = Map.of(
                    "model", model,
                    "input", batch,
                    "dimensions", dimensions);
            requestBody = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.EMBEDDING_FAILED, "请求体序列化失败");
        }

        String url = baseUrl + "/embeddings";
        int lastStatusCode = 0;
        String lastError = null;

        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(60))
                        .header("Authorization", "Bearer " + buildAuthToken())
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                        .build();

                HttpResponse<String> response =
                        httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                lastStatusCode = response.statusCode();

                if (response.statusCode() == 200) {
                    return parseResponse(response.body(), batch.size());
                }

                lastError = extractErrorMessage(response.body());
                log.warn("智谱向量化失败，status={}，第 {} 次尝试，原因={}",
                        response.statusCode(), attempt, lastError);
            } catch (Exception e) {
                lastError = e.getMessage();
                log.warn("智谱向量化调用异常，第 {} 次尝试，原因={}", attempt, e.getMessage());
            }

            if (attempt < MAX_RETRY) {
                sleepBackoff(attempt);
            }
        }

        throw new BusinessException(ErrorCode.EMBEDDING_FAILED,
                "status=" + lastStatusCode + "，原因=" + lastError);
    }

    /**
     * 构造智谱 v4 接口需要的 Bearer Token。
     *
     * <p>如果 API Key 是 {@code id.secret} 形式（包含点号），按智谱要求用 secret 作为 HMAC 密钥，
     * 对 HS256 JWT 签名；如果 Key 本身已是访问令牌（不含点号），则直接原样使用。
     *
     * <p>包私有：便于单元测试验证 JWT 结构。
     */
    String buildAuthToken() {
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

    /**
     * 解析智谱返回的 JSON，提取 data[].embedding 向量。
     *
     * <p>包私有：便于单元测试直接验证 JSON 解析逻辑。</p>
     */
    List<float[]> parseResponse(String body, int expectedCount) {
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode data = root.get("data");
            if (data == null || !data.isArray()) {
                throw new BusinessException(ErrorCode.EMBEDDING_FAILED, "响应缺少 data 字段");
            }

            List<float[]> vectors = new ArrayList<>();
            for (JsonNode item : data) {
                JsonNode embeddingNode = item.get("embedding");
                if (embeddingNode == null || !embeddingNode.isArray()) {
                    throw new BusinessException(ErrorCode.EMBEDDING_FAILED, "响应缺少 embedding 字段");
                }
                float[] vector = new float[embeddingNode.size()];
                for (int i = 0; i < embeddingNode.size(); i++) {
                    vector[i] = (float) embeddingNode.get(i).asDouble();
                }
                vectors.add(vector);
            }

            if (vectors.size() != expectedCount) {
                throw new BusinessException(ErrorCode.EMBEDDING_FAILED,
                        "返回向量数(" + vectors.size() + ")与请求数(" + expectedCount + ")不一致");
            }
            return vectors;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.EMBEDDING_FAILED, "响应解析失败：" + e.getMessage());
        }
    }

    /**
     * 从错误响应里提取 message 字段。
     */
    private String extractErrorMessage(String body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode error = root.get("error");
            if (error != null && error.has("message")) {
                return error.get("message").asText();
            }
            JsonNode message = root.get("message");
            if (message != null) {
                return message.asText();
            }
        } catch (Exception ignored) {
            // 解析失败则回退到原始 body（截断）
        }
        return body == null ? "未知错误" : body.substring(0, Math.min(body.length(), 200));
    }

    /**
     * 指数退避等待，避免高频重试。
     */
    private void sleepBackoff(int attempt) {
        try {
            long millis = 500L * (1L << (attempt - 1));
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
