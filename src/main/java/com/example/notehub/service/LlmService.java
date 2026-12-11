package com.example.notehub.service;

import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import com.example.notehub.common.ZhipuAuthUtil;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * 智谱对话大模型服务。
 *
 * <p>调用智谱 OpenAI 兼容的 chat/completions 接口，把一组对话消息交给大模型，
 * 拿到模型生成的文本回复。RAG 场景下，传给大模型的消息里已经拼好了检索到的资料片段，
 * 模型据此生成"有依据"的回答。</p>
 *
 * <p>请求形如：
 * <pre>{@code
 * POST https://open.bigmodel.cn/api/paas/v4/chat/completions
 * Authorization: Bearer <TOKEN>
 * {"model":"glm-4-flash","messages":[{"role":"system","content":"..."},{"role":"user","content":"..."}]}
 * }</pre>
 *
 * <p>鉴权与 {@link EmbeddingService} 共用 {@link ZhipuAuthUtil}（同一个 ZHIPU_API_KEY）。
 * 失败自动重试（默认 3 次，指数退避）。</p>
 */
@Service
public class LlmService {

    private static final Logger log = LoggerFactory.getLogger(LlmService.class);

    /**
     * 失败重试次数。
     */
    private static final int MAX_RETRY = 3;

    private final String apiKey;
    private final String model;
    private final double temperature;
    private final int maxTokens;
    private final String baseUrl;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public LlmService(@Value("${notehub.embedding.api-key:}") String apiKey,
                      @Value("${notehub.llm.model:glm-4-flash}") String model,
                      @Value("${notehub.llm.temperature:0.7}") double temperature,
                      @Value("${notehub.llm.max-tokens:1024}") int maxTokens,
                      @Value("${notehub.llm.base-url:https://open.bigmodel.cn/api/paas/v4}") String baseUrl,
                      ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.model = model;
        this.temperature = temperature;
        this.maxTokens = maxTokens;
        this.baseUrl = baseUrl;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    /**
     * 调用大模型生成回复。
     *
     * @param messages 对话消息列表（含 system/user/assistant 角色）
     * @return 模型生成的文本内容
     */
    public String chat(List<Message> messages) {
        if (messages == null || messages.isEmpty()) {
            throw new BusinessException(ErrorCode.LLM_FAILED, "对话消息不能为空");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new BusinessException(ErrorCode.LLM_NOT_CONFIGURED,
                    "请先配置环境变量 ZHIPU_API_KEY");
        }

        String requestBody;
        try {
            Map<String, Object> payload = Map.of(
                    "model", model,
                    "messages", messages,
                    "temperature", temperature,
                    "max_tokens", maxTokens);
            requestBody = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.LLM_FAILED, "请求体序列化失败");
        }

        String url = baseUrl + "/chat/completions";
        int lastStatusCode = 0;
        String lastError = null;

        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(60))
                        .header("Authorization", "Bearer " + ZhipuAuthUtil.buildAuthToken(apiKey, objectMapper))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                        .build();

                HttpResponse<String> response =
                        httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                lastStatusCode = response.statusCode();

                if (response.statusCode() == 200) {
                    return parseResponse(response.body());
                }

                lastError = extractErrorMessage(response.body());
                log.warn("大模型调用失败，status={}，第 {} 次尝试，原因={}",
                        response.statusCode(), attempt, lastError);
            } catch (Exception e) {
                lastError = e.getMessage();
                log.warn("大模型调用异常，第 {} 次尝试，原因={}", attempt, e.getMessage());
            }

            if (attempt < MAX_RETRY) {
                sleepBackoff(attempt);
            }
        }

        throw new BusinessException(ErrorCode.LLM_FAILED,
                "status=" + lastStatusCode + "，原因=" + lastError);
    }

    /**
     * 解析大模型响应，提取 choices[0].message.content。
     *
     * <p>包私有：便于单元测试直接验证 JSON 解析逻辑。</p>
     */
    String parseResponse(String body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode choices = root.get("choices");
            if (choices == null || !choices.isArray() || choices.isEmpty()) {
                throw new BusinessException(ErrorCode.LLM_FAILED, "响应缺少 choices 字段");
            }
            JsonNode content = choices.get(0).path("message").get("content");
            if (content == null || content.isNull()) {
                return "";
            }
            return content.asText();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.LLM_FAILED, "响应解析失败：" + e.getMessage());
        }
    }

    /**
     * 一条对话消息（role 为 system/user/assistant，content 为文本内容）。
     *
     * <p>用 record 定义，天然适合"不可变数据载体"；Jackson 3 能直接序列化为
     * {@code {"role":"user","content":"..."}}。</p>
     */
    public record Message(String role, String content) {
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
