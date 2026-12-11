package com.example.notehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import com.example.notehub.entity.ChatSession;
import com.example.notehub.entity.KnowledgeBase;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.ChatSessionMapper;
import com.example.notehub.mapper.KnowledgeBaseMapper;
import com.example.notehub.mapper.SysUserMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 聊天会话服务。
 *
 * <p>核心业务规则：
 * <ul>
 *   <li><b>用户隔离</b>：会话的增删改查都限定在当前登录用户，访问别人的会话按"无权访问"处理；</li>
 *   <li><b>软删除</b>：删除只置 deleted=1，列表默认过滤已删除会话；</li>
 *   <li><b>知识库归属校验</b>：会话可关联一个知识库，必须是当前用户自己的；</li>
 *   <li><b>标题自动生成</b>：创建时用"新对话"，首轮问答后由 ChatService 用用户问题回填摘要。</li>
 * </ul>
 * </p>
 */
@Service
public class ChatSessionService {

    private final ChatSessionMapper chatSessionMapper;
    private final SysUserMapper sysUserMapper;
    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final String defaultModel;

    public ChatSessionService(ChatSessionMapper chatSessionMapper,
                              SysUserMapper sysUserMapper,
                              KnowledgeBaseMapper knowledgeBaseMapper,
                              @Value("${notehub.llm.model:glm-4-flash}") String defaultModel) {
        this.chatSessionMapper = chatSessionMapper;
        this.sysUserMapper = sysUserMapper;
        this.knowledgeBaseMapper = knowledgeBaseMapper;
        this.defaultModel = defaultModel;
    }

    /**
     * 创建新会话。
     *
     * @param username        当前登录用户名
     * @param knowledgeBaseId 可选知识库 ID（null 表示不限定）
     * @return 新建的会话实体
     */
    public ChatSession create(String username, Long knowledgeBaseId) {
        Long userId = resolveUserId(username);

        if (knowledgeBaseId != null) {
            validateKnowledgeBaseOwnership(userId, knowledgeBaseId);
        }

        ChatSession session = new ChatSession();
        session.setUserId(userId);
        session.setKnowledgeBaseId(knowledgeBaseId);
        session.setTitle("新对话");
        session.setModelName(defaultModel);
        session.setDeleted(0);
        session.setCreatedAt(OffsetDateTime.now());
        session.setUpdatedAt(OffsetDateTime.now());
        chatSessionMapper.insert(session);
        return session;
    }

    /**
     * 查询当前用户的会话列表（仅未删除，按更新时间倒序）。
     */
    public List<ChatSession> list(String username) {
        Long userId = resolveUserId(username);
        QueryWrapper<ChatSession> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId)
               .eq("deleted", 0)
               .orderByDesc("updated_at");
        return chatSessionMapper.selectList(wrapper);
    }

    /**
     * 查询单个会话（只能查自己的、未删除的）。
     */
    public ChatSession getOwned(String username, Long sessionId) {
        Long userId = resolveUserId(username);
        QueryWrapper<ChatSession> wrapper = new QueryWrapper<>();
        wrapper.eq("id", sessionId)
               .eq("user_id", userId)
               .eq("deleted", 0);
        ChatSession session = chatSessionMapper.selectOne(wrapper);
        if (session == null) {
            throw new BusinessException(ErrorCode.CHAT_SESSION_FORBIDDEN);
        }
        return session;
    }

    /**
     * 重命名会话（只能改自己的、未删除的）。
     */
    public ChatSession rename(String username, Long sessionId, String title) {
        ChatSession session = getOwned(username, sessionId);
        if (title != null && !title.isBlank()) {
            session.setTitle(title);
        }
        session.setUpdatedAt(OffsetDateTime.now());
        chatSessionMapper.updateById(session);
        return session;
    }

    /**
     * 删除会话（软删除，只能删自己的）。
     */
    public void delete(String username, Long sessionId) {
        ChatSession session = getOwned(username, sessionId);
        session.setDeleted(1);
        session.setUpdatedAt(OffsetDateTime.now());
        chatSessionMapper.updateById(session);
    }

    /**
     * 用首轮问题更新会话标题（截断到 30 字）。
     *
     * <p>仅在标题仍是默认值"新对话"时更新，避免覆盖用户手动改过的标题。</p>
     */
    public void updateTitleFromQuestion(Long sessionId, String question) {
        ChatSession session = chatSessionMapper.selectById(sessionId);
        if (session == null || !"新对话".equals(session.getTitle())) {
            return;
        }
        String title = question.length() > 30 ? question.substring(0, 30) : question;
        session.setTitle(title);
        session.setUpdatedAt(OffsetDateTime.now());
        chatSessionMapper.updateById(session);
    }

    /**
     * 更新会话的更新时间（每轮问答后调用，让活跃会话排前面）。
     */
    public void touch(Long sessionId) {
        ChatSession session = chatSessionMapper.selectById(sessionId);
        if (session == null) {
            return;
        }
        session.setUpdatedAt(OffsetDateTime.now());
        chatSessionMapper.updateById(session);
    }

    /**
     * 根据用户名解析出用户 ID。
     */
    private Long resolveUserId(String username) {
        QueryWrapper<SysUser> wrapper = new QueryWrapper<>();
        wrapper.eq("username", username);
        SysUser user = sysUserMapper.selectOne(wrapper);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return user.getId();
    }

    /**
     * 校验知识库属于当前用户且未删除；否则抛异常。
     */
    private void validateKnowledgeBaseOwnership(Long userId, Long knowledgeBaseId) {
        QueryWrapper<KnowledgeBase> wrapper = new QueryWrapper<>();
        wrapper.eq("id", knowledgeBaseId)
               .eq("user_id", userId)
               .eq("deleted", 0);
        KnowledgeBase kb = knowledgeBaseMapper.selectOne(wrapper);
        if (kb == null) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_FORBIDDEN);
        }
    }
}
