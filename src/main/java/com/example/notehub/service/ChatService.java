package com.example.notehub.service;

import com.example.notehub.entity.ChatMessage;
import com.example.notehub.entity.ChatSession;
import com.example.notehub.vo.ChatAnswerVO;
import com.example.notehub.vo.SearchResultVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * RAG 问答编排服务（阶段六的核心）。
 *
 * <p>一次问答的完整流程：
 * <ol>
 *   <li>校验会话归属（用户隔离），拿到会话关联的知识库；</li>
 *   <li>取最近历史对话，拼进 Prompt；</li>
 *   <li>用当前问题走阶段五的语义检索，拿到相关切片；</li>
 *   <li>PromptBuilder 把"系统提示词 + 资料 + 历史 + 问题"拼成消息列表；</li>
 *   <li>LlmService 调大模型生成答案；</li>
 *   <li>把 user 提问和 assistant 回答两条消息落库，更新会话标题和时间；</li>
 *   <li>返回答案 + 引用来源。</li>
 * </ol>
 *
 * <p>注意：检索复用了阶段五的 {@link SearchService}，因此用户隔离、知识库过滤、
 * pgvector 余弦检索等能力自动复用，不重复实现。</p>
 */
@Service
public class ChatService {

    private final ChatSessionService chatSessionService;
    private final ChatMessageService chatMessageService;
    private final SearchService searchService;
    private final LlmService llmService;
    private final PromptBuilder promptBuilder;
    private final int defaultTopK;
    private final int historyLimit;

    public ChatService(ChatSessionService chatSessionService,
                       ChatMessageService chatMessageService,
                       SearchService searchService,
                       LlmService llmService,
                       PromptBuilder promptBuilder,
                       @Value("${notehub.rag.top-k:5}") int defaultTopK,
                       @Value("${notehub.rag.history-limit:10}") int historyLimit) {
        this.chatSessionService = chatSessionService;
        this.chatMessageService = chatMessageService;
        this.searchService = searchService;
        this.llmService = llmService;
        this.promptBuilder = promptBuilder;
        this.defaultTopK = defaultTopK;
        this.historyLimit = historyLimit;
    }

    /**
     * 在指定会话中提问，返回 RAG 答案。
     *
     * @param username    当前登录用户名
     * @param sessionId   会话 ID（必须属于当前用户）
     * @param question    用户本轮问题
     * @param topK        检索切片数（null 用配置默认值）
     * @return 答案与引用来源
     */
    public ChatAnswerVO ask(String username, Long sessionId, String question, Integer topK) {
        // 1. 校验会话归属 + 拿到知识库范围
        ChatSession session = chatSessionService.getOwned(username, sessionId);
        int k = topK == null ? defaultTopK : topK;

        // 2. 取历史（在保存本轮 user 消息之前，避免把当前问题重复拼进去）
        List<ChatMessage> history = chatMessageService.listRecent(sessionId, historyLimit);

        // 3. 语义检索相关切片（复用阶段五，自动带用户隔离与知识库过滤）
        Long kbId = session.getKnowledgeBaseId();
        List<SearchResultVO> sources = searchService.search(username, question, kbId, k);

        // 4. 拼 Prompt
        List<LlmService.Message> messages = promptBuilder.build(question, sources, history);

        // 5. 调大模型
        String answer = llmService.chat(messages);

        // 6. 落库 user + assistant 两条消息
        ChatMessage userMessage = chatMessageService.save(sessionId, "user", question, null);
        ChatMessage assistantMessage = chatMessageService.save(
                sessionId, "assistant", answer, session.getModelName());

        // 7. 更新会话标题（首轮）与活跃时间
        chatSessionService.updateTitleFromQuestion(sessionId, question);
        chatSessionService.touch(sessionId);

        // 8. 组装返回结果
        ChatAnswerVO vo = new ChatAnswerVO();
        vo.setSessionId(sessionId);
        vo.setUserMessageId(userMessage.getId());
        vo.setAssistantMessageId(assistantMessage.getId());
        vo.setAnswer(answer);
        vo.setSources(sources);
        return vo;
    }
}
