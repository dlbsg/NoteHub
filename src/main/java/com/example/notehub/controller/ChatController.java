package com.example.notehub.controller;

import com.example.notehub.common.Result;
import com.example.notehub.dto.ChatAskDTO;
import com.example.notehub.dto.ChatSessionCreateDTO;
import com.example.notehub.dto.ChatSessionRenameDTO;
import com.example.notehub.entity.ChatMessage;
import com.example.notehub.entity.ChatSession;
import com.example.notehub.service.ChatMessageService;
import com.example.notehub.service.ChatService;
import com.example.notehub.service.ChatSessionService;
import com.example.notehub.vo.ChatAnswerVO;
import com.example.notehub.vo.ChatMessageVO;
import com.example.notehub.vo.ChatSessionVO;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 问答与会话管理接口。
 *
 * <p>所有接口都需要登录，从 SecurityContextHolder 拿当前用户名，
 * 由 Service 层完成用户隔离。接口分组：
 * <ul>
 *   <li>POST /api/chat/ask —— 在会话中提问，返回 RAG 答案；</li>
 *   <li>/api/chat/sessions —— 会话的创建、列表、详情、重命名、删除；</li>
 *   <li>GET /api/chat/sessions/{id}/messages —— 会话的消息历史。</li>
 * </ul>
 * </p>
 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;
    private final ChatSessionService chatSessionService;
    private final ChatMessageService chatMessageService;

    public ChatController(ChatService chatService,
                          ChatSessionService chatSessionService,
                          ChatMessageService chatMessageService) {
        this.chatService = chatService;
        this.chatSessionService = chatSessionService;
        this.chatMessageService = chatMessageService;
    }

    /**
     * 在指定会话中提问（RAG 问答）。
     */
    @PostMapping("/ask")
    public Result<ChatAnswerVO> ask(@Valid @RequestBody ChatAskDTO dto) {
        String username = currentUsername();
        return Result.ok(chatService.ask(username, dto.getSessionId(), dto.getQuestion(), dto.getTopK()));
    }

    /**
     * 创建新会话。
     */
    @PostMapping("/sessions")
    public Result<ChatSessionVO> createSession(@Valid @RequestBody ChatSessionCreateDTO dto) {
        ChatSession session = chatSessionService.create(currentUsername(), dto.getKnowledgeBaseId());
        return Result.ok(toSessionVO(session));
    }

    /**
     * 查询当前用户的会话列表。
     */
    @GetMapping("/sessions")
    public Result<List<ChatSessionVO>> listSessions() {
        List<ChatSession> sessions = chatSessionService.list(currentUsername());
        List<ChatSessionVO> result = new ArrayList<>();
        for (ChatSession session : sessions) {
            result.add(toSessionVO(session));
        }
        return Result.ok(result);
    }

    /**
     * 查询会话详情。
     */
    @GetMapping("/sessions/{id}")
    public Result<ChatSessionVO> getSession(@PathVariable Long id) {
        return Result.ok(toSessionVO(chatSessionService.getOwned(currentUsername(), id)));
    }

    /**
     * 会话重命名。
     */
    @PutMapping("/sessions/{id}")
    public Result<ChatSessionVO> renameSession(@PathVariable Long id,
                                               @Valid @RequestBody ChatSessionRenameDTO dto) {
        ChatSession session = chatSessionService.rename(currentUsername(), id, dto.getTitle());
        return Result.ok(toSessionVO(session));
    }

    /**
     * 删除会话（软删除）。
     */
    @DeleteMapping("/sessions/{id}")
    public Result<Void> deleteSession(@PathVariable Long id) {
        chatSessionService.delete(currentUsername(), id);
        return Result.ok("删除成功", null);
    }

    /**
     * 查询会话的消息历史。
     */
    @GetMapping("/sessions/{id}/messages")
    public Result<List<ChatMessageVO>> listMessages(@PathVariable Long id) {
        // 先校验会话归属，再做消息查询
        chatSessionService.getOwned(currentUsername(), id);
        List<ChatMessage> messages = chatMessageService.listAll(id);
        List<ChatMessageVO> result = new ArrayList<>();
        for (ChatMessage message : messages) {
            result.add(toMessageVO(message));
        }
        return Result.ok(result);
    }

    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication.getName();
    }

    private ChatSessionVO toSessionVO(ChatSession session) {
        ChatSessionVO vo = new ChatSessionVO();
        vo.setId(session.getId());
        vo.setKnowledgeBaseId(session.getKnowledgeBaseId());
        vo.setTitle(session.getTitle());
        vo.setModelName(session.getModelName());
        vo.setCreatedAt(session.getCreatedAt());
        vo.setUpdatedAt(session.getUpdatedAt());
        return vo;
    }

    private ChatMessageVO toMessageVO(ChatMessage message) {
        ChatMessageVO vo = new ChatMessageVO();
        vo.setId(message.getId());
        vo.setSessionId(message.getSessionId());
        vo.setRole(message.getRole());
        vo.setContent(message.getContent());
        vo.setCreatedAt(message.getCreatedAt());
        return vo;
    }
}
