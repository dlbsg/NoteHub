package com.example.notehub.service;

import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import com.example.notehub.entity.ChatMessage;
import com.example.notehub.entity.ChatSession;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.ChatMessageMapper;
import com.example.notehub.mapper.ChatSessionMapper;
import com.example.notehub.mapper.SysUserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 会话与消息集成测试：使用真实 PostgreSQL 验证会话 CRUD、消息落库与用户隔离。
 *
 * <p>不调用大模型（只测会话/消息的数据库操作），事务回滚不留测试数据。</p>
 */
@SpringBootTest
@Transactional
class ChatIntegrationTest {

    @Autowired
    private ChatSessionService chatSessionService;

    @Autowired
    private ChatMessageService chatMessageService;

    @Autowired
    private ChatSessionMapper chatSessionMapper;

    @Autowired
    private ChatMessageMapper chatMessageMapper;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Test
    void sessionCrudAndMessageSave_shouldPersistAndIsolateUsers() {
        String suffix = Long.toString(System.currentTimeMillis());
        SysUser alice = createUser("ca_alice_" + suffix);
        SysUser bob = createUser("ca_bob_" + suffix);

        // Alice 创建会话
        ChatSession session = chatSessionService.create(alice.getUsername(), null);
        assertNotNull(session.getId());
        assertEquals("新对话", session.getTitle());
        assertEquals("glm-4-flash", session.getModelName());

        // 落两条消息
        chatMessageService.save(session.getId(), "user", "你好", null);
        chatMessageService.save(session.getId(), "assistant", "你好，有什么可以帮你", "glm-4-flash");
        List<ChatMessage> messages = chatMessageService.listAll(session.getId());
        assertEquals(2, messages.size());
        assertEquals("user", messages.get(0).getRole());
        assertEquals("assistant", messages.get(1).getRole());

        // 首轮标题自动更新
        chatSessionService.updateTitleFromQuestion(session.getId(), "这是一个比较长的问题用于测试标题截断");
        ChatSession updated = chatSessionMapper.selectById(session.getId());
        assertTrue(updated.getTitle().length() <= 30);

        // Alice 能列出会话，Bob 列出的列表不含它
        assertTrue(chatSessionService.list(alice.getUsername()).stream()
                .anyMatch(s -> s.getId().equals(session.getId())));
        assertTrue(chatSessionService.list(bob.getUsername()).stream()
                .noneMatch(s -> s.getId().equals(session.getId())));

        // Bob 访问 Alice 的会话应抛"无权访问"
        BusinessException ex = assertThrows(BusinessException.class,
                () -> chatSessionService.getOwned(bob.getUsername(), session.getId()));
        assertEquals(ErrorCode.CHAT_SESSION_FORBIDDEN, ex.getErrorCode());

        // 软删除后列表中不再出现
        chatSessionService.delete(alice.getUsername(), session.getId());
        assertTrue(chatSessionService.list(alice.getUsername()).stream()
                .noneMatch(s -> s.getId().equals(session.getId())));
    }

    private SysUser createUser(String username) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword("integration-test");
        user.setCreatedAt(OffsetDateTime.now());
        sysUserMapper.insert(user);
        return user;
    }
}
