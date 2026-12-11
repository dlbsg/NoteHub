package com.example.notehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.entity.ChatMessage;
import com.example.notehub.mapper.ChatMessageMapper;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 聊天消息服务。
 *
 * <p>负责消息的落库和按会话查询历史。消息本身不做用户隔离——
 * 隔离在上一层（ChatSessionService.getOwned）完成：先确认会话属于当前用户，
 * 才允许读写该会话下的消息。</p>
 */
@Service
public class ChatMessageService {

    private final ChatMessageMapper chatMessageMapper;

    public ChatMessageService(ChatMessageMapper chatMessageMapper) {
        this.chatMessageMapper = chatMessageMapper;
    }

    /**
     * 保存一条消息。
     *
     * @param sessionId 会话 ID
     * @param role      角色：user / assistant
     * @param content   消息文本
     * @param modelName 模型名（用户消息传 null）
     */
    public ChatMessage save(Long sessionId, String role, String content, String modelName) {
        ChatMessage message = new ChatMessage();
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setModelName(modelName);
        message.setCreatedAt(OffsetDateTime.now());
        chatMessageMapper.insert(message);
        return message;
    }

    /**
     * 查询某会话的消息历史，按时间正序（早的在前），最多 limit 条最近的。
     *
     * <p>实现：按创建时间倒序取 limit 条，再在 Java 里反转成正序，
     * 保证拼进 Prompt 时对话顺序自然。</p>
     */
    public List<ChatMessage> listRecent(Long sessionId, int limit) {
        QueryWrapper<ChatMessage> wrapper = new QueryWrapper<>();
        wrapper.eq("session_id", sessionId)
               .orderByDesc("created_at")
               .last("LIMIT " + limit);
        List<ChatMessage> recent = chatMessageMapper.selectList(wrapper);
        java.util.Collections.reverse(recent);
        return recent;
    }

    /**
     * 查询某会话的全部消息（时间正序），用于历史消息接口。
     */
    public List<ChatMessage> listAll(Long sessionId) {
        QueryWrapper<ChatMessage> wrapper = new QueryWrapper<>();
        wrapper.eq("session_id", sessionId)
               .orderByAsc("created_at");
        return chatMessageMapper.selectList(wrapper);
    }
}
