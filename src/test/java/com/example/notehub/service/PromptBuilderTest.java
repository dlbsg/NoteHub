package com.example.notehub.service;

import com.example.notehub.entity.ChatMessage;
import com.example.notehub.vo.SearchResultVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * PromptBuilder 单元测试：验证系统提示词、检索资料、历史对话的组装顺序和内容。
 */
class PromptBuilderTest {

    private PromptBuilder builder;

    @BeforeEach
    void setUp() {
        builder = new PromptBuilder();
    }

    /**
     * 正常场景：system 消息应带编号资料，历史按顺序插入，最后是用户问题。
     */
    @Test
    void build_shouldAssembleSystemHistoryAndQuestion() {
        SearchResultVO source1 = new SearchResultVO();
        source1.setDocumentTitle("文档A");
        source1.setKnowledgeBaseName("知识库1");
        source1.setContent("苹果含有维生素。");
        SearchResultVO source2 = new SearchResultVO();
        source2.setDocumentTitle("文档B");
        source2.setKnowledgeBaseName("知识库2");
        source2.setContent("香蕉富含钾。");

        ChatMessage historyUser = new ChatMessage();
        historyUser.setRole("user");
        historyUser.setContent("之前的问题");
        ChatMessage historyAssistant = new ChatMessage();
        historyAssistant.setRole("assistant");
        historyAssistant.setContent("之前的回答");

        List<LlmService.Message> messages = builder.build(
                "苹果有什么营养", List.of(source1, source2),
                List.of(historyUser, historyAssistant));

        assertEquals(4, messages.size());
        assertEquals("system", messages.get(0).role());
        assertTrue(messages.get(0).content().contains("[1]"));
        assertTrue(messages.get(0).content().contains("苹果含有维生素。"));
        assertTrue(messages.get(0).content().contains("[2]"));
        assertEquals("之前的问题", messages.get(1).content());
        assertEquals("之前的回答", messages.get(2).content());
        assertEquals("user", messages.get(3).role());
        assertEquals("苹果有什么营养", messages.get(3).content());
    }

    /**
     * 无检索结果：system 消息应说明"没有检索到任何参考资料"。
     */
    @Test
    void build_noSources_shouldSayNoReference() {
        List<LlmService.Message> messages = builder.build("随便问问", List.of(), List.of());

        assertEquals(2, messages.size());
        assertTrue(messages.get(0).content().contains("没有检索到任何参考资料"));
    }

    /**
     * system 角色的历史消息应被跳过，不重复注入。
     */
    @Test
    void build_shouldSkipSystemRoleInHistory() {
        ChatMessage systemMsg = new ChatMessage();
        systemMsg.setRole("system");
        systemMsg.setContent("历史里的系统消息");

        List<LlmService.Message> messages = builder.build("问题", List.of(), List.of(systemMsg));

        // 只剩 system（新拼的）+ user（当前问题）两条
        assertEquals(2, messages.size());
        assertTrue(messages.stream().noneMatch(m -> "历史里的系统消息".equals(m.content())));
    }
}
