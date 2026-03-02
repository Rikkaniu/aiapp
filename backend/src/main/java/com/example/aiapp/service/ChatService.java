package com.example.aiapp.service;

import com.example.aiapp.dto.ChatRequest;
import com.example.aiapp.entity.Conversation;
import com.example.aiapp.entity.Message;
import com.example.aiapp.repository.ConversationRepository;
import com.example.aiapp.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 对话服务
 * 管理会话创建、消息发送、历史记录
 * 支持多轮上下文对话
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final OllamaService ollamaService;
    private final KnowledgeService knowledgeService;

    /**
     * 发送消息并获取AI回复
     * 支持多轮历史 + RAG知识库增强
     */
    @Transactional
    public Map<String, Object> sendMessage(Long userId, ChatRequest request) {
        // 1. 获取或创建会话
        Conversation conversation;
        if (request.getConversationId() != null) {
            conversation = conversationRepository.findById(request.getConversationId())
                    .orElseThrow(() -> new RuntimeException("会话不存在"));
        } else {
            // 新建会话，以用户第一条消息前20个字符作为标题
            conversation = new Conversation();
            conversation.setUserId(userId);
            String title = request.getMessage().length() > 20
                    ? request.getMessage().substring(0, 20) + "..."
                    : request.getMessage();
            conversation.setTitle(title);
            conversation = conversationRepository.save(conversation);
        }

        // 2. 保存用户消息
        Message userMsg = new Message();
        userMsg.setConversationId(conversation.getId());
        userMsg.setRole("user");
        userMsg.setContent(request.getMessage());
        messageRepository.save(userMsg);

        // 3. 构建上下文消息列表（取最近10轮）
        List<Message> history = messageRepository
                .findByConversationIdOrderByCreatedAtAsc(conversation.getId());
        List<Map<String, String>> messages = new ArrayList<>();

        // 系统提示词
        String systemPrompt = buildSystemPrompt(request, userId);
        messages.add(Map.of("role", "system", "content", systemPrompt));

        // 加入历史消息（最近10轮 = 20条）
        int startIndex = Math.max(0, history.size() - 20);
        for (int i = startIndex; i < history.size(); i++) {
            Message msg = history.get(i);
            messages.add(Map.of("role", msg.getRole(), "content", msg.getContent()));
        }

        // 4. 调用AI
        log.info("调用AI，会话ID: {}, 历史消息数: {}", conversation.getId(), messages.size());
        String aiReply = ollamaService.chat(messages);

        // 5. 保存AI回复
        Message assistantMsg = new Message();
        assistantMsg.setConversationId(conversation.getId());
        assistantMsg.setRole("assistant");
        assistantMsg.setContent(aiReply);
        messageRepository.save(assistantMsg);

        // 6. 更新会话时间
        conversationRepository.save(conversation);

        // 7. 返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("conversationId", conversation.getId());
        result.put("reply", aiReply);
        result.put("title", conversation.getTitle());
        return result;
    }

    /**
     * 构建系统提示词
     * 如果启用RAG知识库，则检索相关文档注入到提示词中
     */
    private String buildSystemPrompt(ChatRequest request, Long userId) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一个专业的AI助手，请用中文回答用户的问题，回答要准确、简洁、有帮助。");

        // RAG增强：从知识库检索相关内容
        if (request.isUseKnowledgeBase() && request.getKbId() != null) {
            String context = knowledgeService.retrieveContext(request.getKbId(), request.getMessage());
            if (!context.isEmpty()) {
                prompt.append("\n\n以下是参考资料，请优先基于这些内容回答：\n");
                prompt.append("---\n");
                prompt.append(context);
                prompt.append("\n---\n");
                prompt.append("如果参考资料中没有相关信息，你可以基于自身知识补充回答。");
            }
        }

        return prompt.toString();
    }

    /**
     * 获取用户所有会话列表
     */
    public List<Conversation> getConversations(Long userId) {
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }

    /**
     * 获取指定会话的消息历史
     */
    public List<Message> getMessages(Long conversationId, Long userId) {
        // 验证会话属于该用户
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("会话不存在"));
        if (!conv.getUserId().equals(userId)) {
            throw new RuntimeException("无权访问该会话");
        }
        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
    }

    /**
     * 删除会话及其所有消息
     */
    @Transactional
    public void deleteConversation(Long conversationId, Long userId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("会话不存在"));
        if (!conv.getUserId().equals(userId)) {
            throw new RuntimeException("无权删除该会话");
        }
        messageRepository.deleteByConversationId(conversationId);
        conversationRepository.deleteById(conversationId);
    }
}
