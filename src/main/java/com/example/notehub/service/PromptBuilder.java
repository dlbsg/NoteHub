package com.example.notehub.service;

import com.example.notehub.entity.ChatMessage;
import com.example.notehub.vo.SearchResultVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * RAG Prompt 组装器。
 *
 * <p>把三样东西拼成一组发给大模型的消息：
 * <ol>
 *   <li><b>系统提示词</b>：规定模型"只依据给定资料回答，资料不足就说不知道"，并附带上编号的检索片段；</li>
 *   <li><b>历史对话</b>：最近若干轮 user/assistant 消息，提供上下文；</li>
 *   <li><b>当前问题</b>：用户本轮输入。</li>
 * </ol>
 *
 * <p>这样模型回答时能"看着资料说"，并把引用编号带出来，降低胡编乱造（幻觉）。</p>
 */
@Component
public class PromptBuilder {

    /**
     * 系统提示词模板：强调依据资料、带引用、资料不足时如实说明。
     */
    private static final String SYSTEM_TEMPLATE = """
            你是一个知识库问答助手。请严格依据下面提供的【参考资料】回答用户问题。
            
            要求：
            1. 只使用参考资料中的信息，不要编造资料里没有的内容。
            2. 回答时若用到了某条资料，请在句末标注其编号，例如 [1]、[2]。
            3. 如果参考资料不足以回答问题，请明确说"根据现有资料无法回答该问题"，不要猜测。
            4. 回答用中文，简洁清晰。
            
            【参考资料】
            %s
            """;

    /**
     * 组装发给大模型的消息列表。
     *
     * @param question     用户本轮问题
     * @param results      检索到的切片（已按相关度排序）
     * @param history      最近的历史消息（时间正序，不含本轮问题）
     * @return 可直接交给 {@link LlmService#chat(List)} 的消息列表
     */
    public List<LlmService.Message> build(String question,
                                          List<SearchResultVO> results,
                                          List<ChatMessage> history) {
        List<LlmService.Message> messages = new ArrayList<>();

        messages.add(new LlmService.Message("system", buildSystemPrompt(results)));

        if (history != null) {
            for (ChatMessage msg : history) {
                // 只保留 user/assistant 角色，system 消息不重复带
                if ("user".equals(msg.getRole()) || "assistant".equals(msg.getRole())) {
                    messages.add(new LlmService.Message(msg.getRole(), msg.getContent()));
                }
            }
        }

        messages.add(new LlmService.Message("user", question));
        return messages;
    }

    /**
     * 生成系统提示词，把检索资料按 [1] [2] 编号拼进去。
     */
    private String buildSystemPrompt(List<SearchResultVO> results) {
        if (results == null || results.isEmpty()) {
            return String.format(SYSTEM_TEMPLATE, "（没有检索到任何参考资料）");
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < results.size(); i++) {
            SearchResultVO r = results.get(i);
            sb.append('[').append(i + 1).append(']')
              .append(" 来源文档：").append(r.getDocumentTitle())
              .append("（知识库：").append(r.getKnowledgeBaseName()).append("）\n")
              .append(r.getContent())
              .append("\n\n");
        }
        return String.format(SYSTEM_TEMPLATE, sb.toString());
    }
}
