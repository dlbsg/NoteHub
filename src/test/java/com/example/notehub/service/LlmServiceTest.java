package com.example.notehub.service;

import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * LlmService 单元测试：验证智谱对话响应的解析逻辑。
 *
 * <p>不发起真实网络请求，仅验证 parseResponse 能否正确提取
 * choices[0].message.content，以及异常场景。</p>
 */
class LlmServiceTest {

    private LlmService service;

    @BeforeEach
    void setUp() {
        service = new LlmService("", "glm-4-flash", 0.7, 1024,
                "https://open.bigmodel.cn/api/paas/v4", new ObjectMapper());
    }

    /**
     * 正常解析：标准 OpenAI 兼容响应结构应提取出回答文本。
     */
    @Test
    void parseResponse_validBody_shouldExtractContent() {
        String body = """
                {
                  "id": "chatcmpl-123",
                  "model": "glm-4-flash",
                  "choices": [
                    {"index": 0, "message": {"role": "assistant", "content": "这是回答"},
                     "finish_reason": "stop"}
                  ],
                  "usage": {"prompt_tokens": 10, "completion_tokens": 5, "total_tokens": 15}
                }
                """;

        String result = service.parseResponse(body);

        assertEquals("这是回答", result);
    }

    /**
     * 缺少 choices：应抛出业务异常。
     */
    @Test
    void parseResponse_missingChoices_shouldThrow() {
        String body = "{\"model\":\"glm-4-flash\"}";
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.parseResponse(body));
        assertEquals(ErrorCode.LLM_FAILED, ex.getErrorCode());
    }

    /**
     * content 为 null：返回空字符串，不抛异常（部分模型流式结束时会这样）。
     */
    @Test
    void parseResponse_nullContent_shouldReturnEmpty() {
        String body = """
                {"choices": [{"message": {"role": "assistant", "content": null}}]}
                """;
        assertEquals("", service.parseResponse(body));
    }
}
