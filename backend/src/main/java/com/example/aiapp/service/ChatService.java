package com.example.aiapp.service;

import com.example.aiapp.dto.ChatRequest;
import com.example.aiapp.entity.Conversation;
import com.example.aiapp.entity.Message;
import com.example.aiapp.exception.BusinessException;
import com.example.aiapp.repository.ConversationRepository;
import com.example.aiapp.repository.MessageRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ExecutorService;

/**
 * 对话服务（优化版）
 *
 * <p>主要改动：
 * <ol>
 *   <li>使用 {@code BusinessException} 替代 RuntimeException，错误码更明确</li>
 *   <li>流式线程池由 {@code AsyncConfig#sseExecutor} 注入，避免无限建线程</li>
 *   <li>历史消息条数改为可配置常量</li>
 *   <li>SSE 错误事件携带标准 JSON，前端可统一处理</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private static final int MAX_HISTORY = 20;

    private final ConversationRepository conversationRepository;
    private final MessageRepository      messageRepository;
    private final OllamaService          ollamaService;
    private final KnowledgeService       knowledgeService;
    private final ObjectMapper           objectMapper = new ObjectMapper();

    /** 注入有界线程池，替换原来的 Executors.newCachedThreadPool() */
    @Qualifier("sseExecutor")
    private final ExecutorService sseExecutor;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    @Value("${ollama.base-url}")
    private String ollamaBaseUrl;

    @Value("${ollama.chat-model}")
    private String chatModel;

    // ===================================================================
    //  普通模式（完整回复）
    // ===================================================================

    @Transactional
    public Map<String, Object> sendMessage(Long userId, ChatRequest request) {
        Conversation conversation = getOrCreateConversation(userId, request);
        saveMessage(conversation.getId(), "user", request.getMessage());

        List<Map<String, String>> messages = buildMessages(conversation.getId(), request);
        String aiReply = ollamaService.chat(messages);

        saveMessage(conversation.getId(), "assistant", aiReply);
        conversationRepository.save(conversation);

        Map<String, Object> result = new HashMap<>();
        result.put("conversationId", conversation.getId());
        result.put("reply", aiReply);
        result.put("title", conversation.getTitle());
        return result;
    }

    // ===================================================================
    //  流式模式（SSE 打字机）
    // ===================================================================

    public void sendMessageStream(Long userId, ChatRequest request, SseEmitter emitter) {
        sseExecutor.submit(() -> {
            try {
                Conversation conversation = getOrCreateConversation(userId, request);
                saveMessage(conversation.getId(), "user", request.getMessage());

                // 发送会话元信息
                Map<String, Object> meta = Map.of(
                        "type",           "meta",
                        "conversationId", conversation.getId(),
                        "title",          conversation.getTitle()
                );
                emitter.send(SseEmitter.event()
                        .name("meta")
                        .data(objectMapper.writeValueAsString(meta)));

                // 构建请求体
                List<Map<String, String>> messages = buildMessages(conversation.getId(), request);
                Map<String, Object> reqBody = Map.of(
                        "model",    chatModel,
                        "messages", messages,
                        "stream",   true
                );

                HttpRequest httpRequest = HttpRequest.newBuilder()
                        .uri(URI.create(ollamaBaseUrl + "/api/chat"))
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(120))
                        .POST(HttpRequest.BodyPublishers.ofString(
                                objectMapper.writeValueAsString(reqBody), StandardCharsets.UTF_8))
                        .build();

                StringBuilder fullReply = new StringBuilder();

                HttpResponse<java.io.InputStream> response = httpClient.send(
                        httpRequest, HttpResponse.BodyHandlers.ofInputStream());

                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.isBlank()) continue;
                        try {
                            JsonNode node  = objectMapper.readTree(line);
                            String   token = node.path("message").path("content").asText();
                            boolean  done  = node.path("done").asBoolean(false);

                            if (!token.isEmpty()) {
                                fullReply.append(token);
                                Map<String, String> tokenData = Map.of("type", "token", "content", token);
                                emitter.send(SseEmitter.event()
                                        .name("token")
                                        .data(objectMapper.writeValueAsString(tokenData)));
                            }
                            if (done) break;
                        } catch (Exception ignored) { /* 忽略单行解析错误 */ }
                    }
                }

                // 持久化完整回复
                String reply = fullReply.toString();
                if (!reply.isBlank()) {
                    saveMessage(conversation.getId(), "assistant", reply);
                    conversationRepository.save(conversation);
                }

                emitter.send(SseEmitter.event().name("done").data("{\"type\":\"done\"}"));
                emitter.complete();

            } catch (Exception e) {
                log.error("SSE 流式输出异常: {}", e.getMessage(), e);
                try {
                    String errJson = objectMapper.writeValueAsString(
                            Map.of("type", "error", "message", e.getMessage()));
                    emitter.send(SseEmitter.event().name("error").data(errJson));
                    emitter.completeWithError(e);
                } catch (Exception ignored) {}
            }
        });
    }

    // ===================================================================
    //  导出为 HTML
    // ===================================================================

    public String exportConversationAsHtml(Long conversationId, Long userId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> BusinessException.notFound("会话"));
        if (!conv.getUserId().equals(userId)) throw BusinessException.forbidden();

        List<Message> messages = messageRepository
                .findByConversationIdOrderByCreatedAtAsc(conversationId);

        StringBuilder html = new StringBuilder();
        html.append("""
            <!DOCTYPE html>
            <html lang="zh-CN">
            <head>
            <meta charset="UTF-8">
            <title>%s - 对话记录</title>
            <style>
              body{font-family:'Microsoft YaHei',Arial,sans-serif;max-width:800px;margin:0 auto;padding:28px;color:#333}
              h1{font-size:20px;border-bottom:2px solid #5b6cf9;padding-bottom:10px;color:#1a1d2e}
              .meta{color:#9199b8;font-size:13px;margin-bottom:24px}
              .message{margin-bottom:16px;display:flex;gap:12px}
              .message.user{flex-direction:row-reverse}
              .avatar{width:36px;height:36px;border-radius:9px;display:flex;align-items:center;justify-content:center;font-weight:bold;font-size:13px;flex-shrink:0}
              .user .avatar{background:linear-gradient(135deg,#5b6cf9,#3d4fd9);color:#fff}
              .assistant .avatar{background:linear-gradient(135deg,#06c8a8,#4facfe);color:#fff}
              .bubble{padding:10px 14px;border-radius:10px;max-width:88%;line-height:1.75;font-size:14px}
              .user .bubble{background:#eef0ff}
              .assistant .bubble{background:#f8f9fd;border:1px solid #e6e9f4}
              .time{font-size:11px;color:#c2c8e4;margin-top:4px}
              @media print{body{padding:0}}
            </style>
            </head>
            <body>
            <h1>💬 %s</h1>
            <p class="meta">导出时间：%s &nbsp;|&nbsp; 共 %d 条消息</p>
            """.formatted(
                conv.getTitle(), conv.getTitle(),
                java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                messages.size()
        ));

        for (Message msg : messages) {
            String role      = msg.getRole();
            String avatar    = "user".equals(role) ? "我" : "AI";
            String content   = escapeHtml(msg.getContent()).replace("\n", "<br>");
            String time      = msg.getCreatedAt() != null
                    ? msg.getCreatedAt().format(DateTimeFormatter.ofPattern("HH:mm:ss")) : "";

            html.append("""
                <div class="message %s">
                  <div class="avatar">%s</div>
                  <div>
                    <div class="bubble">%s</div>
                    <div class="time">%s</div>
                  </div>
                </div>
                """.formatted(role, avatar, content, time));
        }

        html.append("</body></html>");
        return html.toString();
    }

    // ===================================================================
    //  查询 / 删除
    // ===================================================================

    public List<Conversation> getConversations(Long userId) {
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }

    public List<Message> getMessages(Long conversationId, Long userId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> BusinessException.notFound("会话"));
        if (!conv.getUserId().equals(userId)) throw BusinessException.forbidden();
        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
    }

    @Transactional
    public void deleteConversation(Long conversationId, Long userId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> BusinessException.notFound("会话"));
        if (!conv.getUserId().equals(userId)) throw BusinessException.forbidden();
        messageRepository.deleteByConversationId(conversationId);
        conversationRepository.deleteById(conversationId);
    }

    // ===================================================================
    //  私有辅助方法
    // ===================================================================

    private Conversation getOrCreateConversation(Long userId, ChatRequest request) {
        if (request.getConversationId() != null) {
            return conversationRepository.findById(request.getConversationId())
                    .orElseThrow(() -> BusinessException.notFound("会话"));
        }
        Conversation conv = new Conversation();
        conv.setUserId(userId);
        String msg   = request.getMessage();
        String title = msg.length() > 20 ? msg.substring(0, 20) + "…" : msg;
        conv.setTitle(title);
        return conversationRepository.save(conv);
    }

    private Message saveMessage(Long convId, String role, String content) {
        Message msg = new Message();
        msg.setConversationId(convId);
        msg.setRole(role);
        msg.setContent(content);
        return messageRepository.save(msg);
    }

    private List<Map<String, String>> buildMessages(Long convId, ChatRequest request) {
        List<Map<String, String>> messages = new ArrayList<>();

        // 系统提示词
        String systemPrompt = "你是一个专业的AI助手，请用中文回答，回答要准确、简洁。";
        if (request.isUseKnowledgeBase() && request.getKbId() != null) {
            String context = knowledgeService.retrieveContext(request.getKbId(), request.getMessage());
            if (!context.isEmpty()) {
                systemPrompt += "\n\n请基于以下参考资料回答，不要引用超出资料范围的内容：\n---\n"
                        + context + "\n---";
            }
        }
        messages.add(Map.of("role", "system", "content", systemPrompt));

        // 历史消息（最近 MAX_HISTORY 条）
        List<Message> history = messageRepository
                .findByConversationIdOrderByCreatedAtAsc(convId);
        int start = Math.max(0, history.size() - MAX_HISTORY);
        for (int i = start; i < history.size(); i++) {
            Message m = history.get(i);
            messages.add(Map.of("role", m.getRole(), "content", m.getContent()));
        }
        return messages;
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;");
    }
}
