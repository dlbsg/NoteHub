package com.example.notehub.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 文档切片算法单元测试：验证「按段落聚合 + 超长二次切」策略。
 *
 * <p>不依赖数据库，直接测 DocumentChunkService.split 的纯逻辑。</p>
 */
class DocumentChunkServiceTest {

    private final DocumentChunkService service = new DocumentChunkService(null, null, null);

    /**
     * 短文本：整篇不足一个切片大小，应切成一个切片
     */
    @Test
    void split_shortText_shouldReturnSingleChunk() {
        String content = "这是一段很短的文本。";
        List<String> chunks = service.split(content);
        assertEquals(1, chunks.size());
        assertEquals("这是一段很短的文本。", chunks.get(0));
    }

    /**
     * 空内容 / 纯空白：不产生切片
     */
    @Test
    void split_blankContent_shouldReturnEmpty() {
        assertTrue(service.split("").isEmpty());
        assertTrue(service.split("   \n\n  ").isEmpty());
    }

    /**
     * 多段落：小段落聚合成一个切片
     */
    @Test
    void split_multipleParagraphs_shouldAggregate() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            sb.append("第").append(i).append("段内容。\n");
        }
        List<String> chunks = service.split(sb.toString());
        // 10 个短段落总长不足 500，应聚合成一个切片
        assertEquals(1, chunks.size());
    }

    /**
     * 超长段落：按固定大小二次切，切片数 > 1，且每段不超过切片大小
     */
    @Test
    void split_longParagraph_shouldSplitIntoMultiple() {
        // 生成 1500 字的无换行段落
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1500; i++) {
            sb.append("字");
        }
        List<String> chunks = service.split(sb.toString());
        assertTrue(chunks.size() > 1, "超长段落应被切成多段，实际=" + chunks.size());
        for (String chunk : chunks) {
            assertTrue(chunk.length() <= 500, "单个切片不应超过 500 字符");
        }
    }

    /**
     * 重叠验证：超长段落二次切后，相邻切片有重叠
     */
    @Test
    void split_longParagraph_shouldHaveOverlap() {
        // 生成 1000 字无换行段落
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            sb.append("a");
        }
        List<String> chunks = service.split(sb.toString());
        assertTrue(chunks.size() >= 2);
        // 第 1 段结尾和第 2 段开头应有重叠（第 2 段开头 = 第 1 段结尾回退 50 字）
        String first = chunks.get(0);
        String second = chunks.get(1);
        String firstTail = first.substring(first.length() - 50);
        String secondHead = second.substring(0, 50);
        assertEquals(firstTail, secondHead, "相邻切片应有 50 字符重叠");
    }
}
