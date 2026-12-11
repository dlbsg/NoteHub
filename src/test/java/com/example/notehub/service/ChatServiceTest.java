package com.example.notehub.service;

import com.example.notehub.entity.ChatMessage;
import com.example.notehub.entity.ChatSession;
import com.example.notehub.vo.ChatAnswerVO;
import com.example.notehub.vo.SearchResultVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ChatService 单元测试：验证 RAG 问答编排流程。
 *
 * <p>所有外部依赖（会话/消息服务、检索、LLM、Prompt）都 mock，
 * 只验证编排逻辑：校验会话 → 检索 → 拼 Prompt → 调 LLM → 落库两条消息 → 更新会话。</p>
 */
class ChatServiceTest {

    private ChatSessionService chatSessionService;
    private ChatMessageService chatMessageService;
    private SearchService searchService;
    private LlmService llmService;
    private ChatService chatService;

    @BeforeEach
    void setUp() {
        chatSessionService = mock(ChatSessionService.class);
        chatMessageService = mock(ChatMessageService.class);
        searchService = mock(SearchService.class);
        llmService = mock(LlmService.class);
        PromptBuilder promptBuilder = new PromptBuilder();
        chatService = new ChatService(chatSessionService, chatMessageService,
                searchService, llmService, promptBuilder, 5, 10);
    }

    /**
     * 正常问答：应检索、调 LLM、落两条消息、返回答案与引用。
     */
    @Test
    void ask_shouldRunFullRagFlow() {
        ChatSession session = new ChatSession();
        session.setId(7L);
        session.setKnowledgeBaseId(3L);
        session.setModelName("glm-4-flash");
        when(chatSessionService.getOwned("alice", 7L)).thenReturn(session);
        when(chatMessageService.listRecent(7L, 10)).thenReturn(List.of());

        SearchResultVO source = new SearchResultVO();
        source.setContent("资料内容");
        source.setDocumentTitle("文档");
        when(searchService.search("alice", "问题", 3L, 5)).thenReturn(List.of(source));
        when(llmService.chat(any())).thenReturn("模型答案");

        ChatMessage userMsg = new ChatMessage();
        userMsg.setId(100L);
        ChatMessage assistantMsg = new ChatMessage();
        assistantMsg.setId(101L);
        when(chatMessageService.save(eq(7L), eq("user"), eq("问题"), isNull())).thenReturn(userMsg);
        when(chatMessageService.save(eq(7L), eq("assistant"), eq("模型答案"), eq("glm-4-flash")))
                .thenReturn(assistantMsg);

        ChatAnswerVO result = chatService.ask("alice", 7L, "问题", null);

        assertNotNull(result);
        assertEquals(7L, result.getSessionId());
        assertEquals("模型答案", result.getAnswer());
        assertEquals(100L, result.getUserMessageId());
        assertEquals(101L, result.getAssistantMessageId());
        assertEquals(1, result.getSources().size());

        // 验证检索用了会话绑定的知识库
        verify(searchService).search("alice", "问题", 3L, 5);
        // 验证 user 和 assistant 两条消息都落库
        verify(chatMessageService).save(eq(7L), eq("user"), eq("问题"), isNull());
        verify(chatMessageService).save(eq(7L), eq("assistant"), eq("模型答案"), eq("glm-4-flash"));
        // 验证会话标题和时间被更新
        verify(chatSessionService).updateTitleFromQuestion(7L, "问题");
        verify(chatSessionService).touch(7L);
    }

    /**
     * 自定义 topK 应传给检索服务。
     */
    @Test
    void ask_withCustomTopK_shouldPassToSearch() {
        ChatSession session = new ChatSession();
        session.setId(1L);
        session.setModelName("glm-4-flash");
        when(chatSessionService.getOwned("bob", 1L)).thenReturn(session);
        when(chatMessageService.listRecent(anyLong(), anyInt())).thenReturn(List.of());
        when(searchService.search(anyString(), anyString(), any(), anyInt())).thenReturn(List.of());
        when(llmService.chat(any())).thenReturn("答案");
        when(chatMessageService.save(anyLong(), anyString(), anyString(), any()))
                .thenReturn(new ChatMessage());

        chatService.ask("bob", 1L, "问题", 12);

        verify(searchService).search("bob", "问题", null, 12);
    }
}
