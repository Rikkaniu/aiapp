package com.example.aiapp.service;

import com.example.aiapp.dto.ChatRequest;
import com.example.aiapp.entity.Conversation;
import com.example.aiapp.entity.Message;
import com.example.aiapp.repository.ConversationRepository;
import com.example.aiapp.repository.MessageRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import java.util.concurrent.Executors;

/**
 * 对话服务
 * v2新增：流式输出（SSE打字机效果）、导出为HTML
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final OllamaService ollamaService;
    private final KnowledgeService knowledgeService;

    @Value("${ollama.base-url}")
    private String ollamaBaseUrl;

    @Value("${ollama.chat-model}")
    private String chatModel;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30)).build();

    // ========== 普通发送（完整回复） ==========

    @Transactional
    public Map<String, Object> sendMessage(Long userId, ChatRequest request) {
        Conversation conversation = getOrCreateConversation(userId, request);

        Message userMsg = saveMessage(conversation.getId(), "user", request.getMessage());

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

    // ========== ✅ 流式发送（SSE打字机效果） ==========

    public void sendMessageStream(Long userId, ChatRequest request, SseEmitter emitter) {
        executor.submit(() -> {
            try {
                // 1. 获取/创建会话
                Conversation conversation = getOrCreateConversation(userId, request);
                saveMessage(conversation.getId(), "user", request.getMessage());

                // 先把conversationId发给前端
                Map<String, Object> meta = new HashMap<>();
                meta.put("type", "meta");
                meta.put("conversationId", conversation.getId());
                meta.put("title", conversation.getTitle());
                emitter.send(SseEmitter.event().name("meta").data(objectMapper.writeValueAsString(meta)));

                // 2. 构建请求体（stream=true）
                List<Map<String, String>> messages = buildMessages(conversation.getId(), request);
                ObjectNode reqBody = objectMapper.createObjectNode();
                reqBody.put("model", chatModel);
                reqBody.put("stream", true);
                ArrayNode msgsNode = reqBody.putArray("messages");
                for (Map<String, String> msg : messages) {
                    ObjectNode m = msgsNode.addObject();
                    m.put("role", msg.get("role"));
                    m.put("content", msg.get("content"));
                }

                // 3. 流式请求Ollama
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
                            JsonNode node = objectMapper.readTree(line);
                            String token = node.path("message").path("content").asText();
                            boolean done = node.path("done").asBoolean(false);

                            if (!token.isEmpty()) {
                                fullReply.append(token);
                                // 逐token发送给前端
                                Map<String, String> tokenData = Map.of("type", "token", "content", token);
                                emitter.send(SseEmitter.event()
                                        .name("token")
                                        .data(objectMapper.writeValueAsString(tokenData)));
                            }

                            if (done) break;
                        } catch (Exception e) {
                            // 忽略单行解析错误
                        }
                    }
                }

                // 4. 保存完整回复到数据库
                String reply = fullReply.toString();
                if (!reply.isBlank()) {
                    saveMessage(conversation.getId(), "assistant", reply);
                    conversationRepository.save(conversation);
                }

                // 5. 发送结束信号
                emitter.send(SseEmitter.event().name("done").data("{\"type\":\"done\"}"));
                emitter.complete();

            } catch (Exception e) {
                log.error("流式输出失败: {}", e.getMessage());
                try {
                    emitter.send(SseEmitter.event().name("error")
                            .data("{\"type\":\"error\",\"message\":\"" + e.getMessage() + "\"}"));
                    emitter.complete();
                } catch (Exception ignored) {}
            }
        });
    }

    // ========== ✅ 导出对话为HTML ==========

    public String exportConversationAsHtml(Long conversationId, Long userId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("会话不存在"));
        if (!conv.getUserId().equals(userId)) throw new RuntimeException("无权访问");

        List<Message> messages = messageRepository
                .findByConversationIdOrderByCreatedAtAsc(conversationId);

        StringBuilder html = new StringBuilder();
        html.append("""
            <!DOCTYPE html>
            <html lang="zh-CN">
            <head>
            <meta charset="UTF-8">
            <title>对话记录 - %s</title>
            <style>
              body { font-family: 'Microsoft YaHei', Arial, sans-serif; max-width: 800px; margin: 0 auto; padding: 24px; color: #333; }
              h1 { font-size: 20px; border-bottom: 2px solid #667eea; padding-bottom: 10px; color: #1a1a2e; }
              .meta { color: #999; font-size: 13px; margin-bottom: 24px; }
              .message { margin-bottom: 16px; display: flex; gap: 12px; }
              .avatar { width: 36px; height: 36px; border-radius: 50%; display:flex; align-items:center; justify-content:center; font-weight:bold; font-size:13px; flex-shrink:0; }
              .user .avatar { background: #667eea; color: white; }
              .assistant .avatar { background: #f093fb; color: white; }
              .bubble { padding: 10px 14px; border-radius: 10px; max-width: 90%%; line-height: 1.7; font-size: 14px; }
              .user .bubble { background: #f0f0ff; }
              .assistant .bubble { background: #f9f9f9; border: 1px solid #eee; }
              .time { font-size: 11px; color: #bbb; margin-top: 4px; }
              @media print { body { padding: 0; } }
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
            String role = msg.getRole();
            String avatarText = "user".equals(role) ? "我" : "AI";
            String content = escapeHtml(msg.getContent()).replace("\n", "<br>");
            String time = msg.getCreatedAt() != null
                    ? msg.getCreatedAt().format(DateTimeFormatter.ofPattern("HH:mm:ss")) : "";

            html.append("""
                <div class="message %s">
                  <div class="avatar">%s</div>
                  <div>
                    <div class="bubble">%s</div>
                    <div class="time">%s</div>
                  </div>
                </div>
                """.formatted(role, avatarText, content, time));
        }

        html.append("""
            <script>window.onload = function(){ window.print(); }</script>
            </body></html>
            """);

        return html.toString();
    }

    // ========== 私有辅助方法 ==========

    private Conversation getOrCreateConversation(Long userId, ChatRequest request) {
        if (request.getConversationId() != null) {
            return conversationRepository.findById(request.getConversationId())
                    .orElseThrow(() -> new RuntimeException("会话不存在"));
        }
        Conversation conv = new Conversation();
        conv.setUserId(userId);
        String title = request.getMessage().length() > 20
                ? request.getMessage().substring(0, 20) + "..."
                : request.getMessage();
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
                systemPrompt += "\n\n参考以下资料回答：\n---\n" + context + "\n---";
            }
        }
        messages.add(Map.of("role", "system", "content", systemPrompt));

        // 历史消息（最近20条）
        List<Message> history = messageRepository.findByConversationIdOrderByCreatedAtAsc(convId);
        int start = Math.max(0, history.size() - 20);
        for (int i = start; i < history.size(); i++) {
            Message m = history.get(i);
            messages.add(Map.of("role", m.getRole(), "content", m.getContent()));
        }
        return messages;
    }

    public List<Conversation> getConversations(Long userId) {
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }

    public List<Message> getMessages(Long conversationId, Long userId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("会话不存在"));
        if (!conv.getUserId().equals(userId)) throw new RuntimeException("无权访问");
        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
    }

    @Transactional
    public void deleteConversation(Long conversationId, Long userId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new RuntimeException("会话不存在"));
        if (!conv.getUserId().equals(userId)) throw new RuntimeException("无权删除");
        messageRepository.deleteByConversationId(conversationId);
        conversationRepository.deleteById(conversationId);
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
