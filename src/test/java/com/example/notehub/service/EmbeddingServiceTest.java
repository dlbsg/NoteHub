package com.example.notehub.service;

import com.example.notehub.common.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * EmbeddingService 单元测试：验证智谱接口响应的 JSON 解析逻辑。
 *
 * <p>不发起真实网络请求，仅验证 parseResponse 对智谱返回结构的解析是否正确，
 * 以及异常场景（缺字段、数量不匹配）是否抛出业务异常。</p>
 */
class EmbeddingServiceTest {

    private EmbeddingService service;

    @BeforeEach
    void setUp() {
        // apiKey 传空串即可，本测试不触发真实请求
        service = new EmbeddingService("", "embedding-3", 1024,
                "https://open.bigmodel.cn/api/paas/v4", new ObjectMapper());
    }

    /**
     * 正常解析：智谱标准响应结构应被正确提取为 float[]。
     */
    @Test
    void parseResponse_validBody_shouldExtractVectors() {
        String body = """
                {
                  "model": "embedding-3",
                  "object": "list",
                  "data": [
                    {"index": 0, "object": "embedding", "embedding": [0.1, 0.2, 0.3]},
                    {"index": 1, "object": "embedding", "embedding": [-0.5, 0.0, 1.5]}
                  ],
                  "usage": {"prompt_tokens": 6, "total_tokens": 6}
                }
                """;

        List<float[]> result = service.parseResponse(body, 2);

        assertEquals(2, result.size());
        assertEquals(0.1f, result.get(0)[0], 0.0001f);
        assertEquals(0.3f, result.get(0)[2], 0.0001f);
        assertEquals(-0.5f, result.get(1)[0], 0.0001f);
        assertEquals(1.5f, result.get(1)[2], 0.0001f);
    }

    /**
     * 缺少 data 字段：应抛出向量化失败的业务异常。
     */
    @Test
    void parseResponse_missingData_shouldThrow() {
        String body = "{\"model\":\"embedding-3\"}";
        assertThrows(BusinessException.class, () -> service.parseResponse(body, 1));
    }

    /**
     * 返回数量与请求数量不一致：应抛出业务异常。
     */
    @Test
    void parseResponse_countMismatch_shouldThrow() {
        String body = """
                {"data": [{"embedding": [0.1, 0.2]}]}
                """;
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.parseResponse(body, 3));
        assertTrue(ex.getMessage().contains("不一致"));
    }

    /**
     * id.secret 形式的 Key 应生成三段式 HS256 JWT，且 payload 携带 api_key/exp/timestamp。
     */
    @Test
    void buildAuthToken_idSecret_shouldGenerateJwt() {
        EmbeddingService jwtService = new EmbeddingService("test-id.test-secret",
                "embedding-3", 1024, "https://open.bigmodel.cn/api/paas/v4", new ObjectMapper());

        String token = jwtService.buildAuthToken();
        String[] parts = token.split("\\.");

        assertEquals(3, parts.length);
        String header = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        assertTrue(header.contains("\"alg\":\"HS256\""));
        assertTrue(header.contains("\"sign_type\":\"SIGN\""));
        assertTrue(payload.contains("\"api_key\":\"test-id\""));
        assertTrue(payload.contains("\"exp\":"));
        assertTrue(payload.contains("\"timestamp\":"));
    }

    /**
     * 不含点号的 Key 直接作为 Bearer Token 原样返回。
     */
    @Test
    void buildAuthToken_rawKey_shouldReturnAsIs() {
        EmbeddingService rawService = new EmbeddingService("raw-token",
                "embedding-3", 1024, "https://open.bigmodel.cn/api/paas/v4", new ObjectMapper());

        assertEquals("raw-token", rawService.buildAuthToken());
    }
}
