package com.example.aiapp.controller;

import com.example.aiapp.dto.ApiResponse;
import com.example.aiapp.dto.ChatRequest;
import com.example.aiapp.entity.Conversation;
import com.example.aiapp.entity.Message;
import com.example.aiapp.entity.User;
import com.example.aiapp.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * 对话控制器
 *
 * <p>异常处理已下沉至 {@code GlobalExceptionHandler}，
 * Controller 层只需关注业务逻辑，不再写 try-catch。
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    /** 普通发送消息 */
    @PostMapping("/send")
    public ApiResponse<Map<String, Object>> sendMessage(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ChatRequest request) {
        return ApiResponse.success(chatService.sendMessage(user.getId(), request));
    }

    /** 流式发送消息（SSE 打字机效果） */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamMessage(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(120_000L);
        chatService.sendMessageStream(user.getId(), request, emitter);
        return emitter;
    }

    /** 获取会话列表 */
    @GetMapping("/conversations")
    public ApiResponse<List<Conversation>> getConversations(
            @AuthenticationPrincipal User user) {
        return ApiResponse.success(chatService.getConversations(user.getId()));
    }

    /** 获取消息历史 */
    @GetMapping("/{conversationId}/messages")
    public ApiResponse<List<Message>> getMessages(
            @AuthenticationPrincipal User user,
            @PathVariable Long conversationId) {
        return ApiResponse.success(chatService.getMessages(conversationId, user.getId()));
    }

    /** 导出对话为 HTML（浏览器可直接打印为 PDF） */
    @GetMapping(value = "/{conversationId}/export", produces = MediaType.TEXT_HTML_VALUE)
    public String exportConversation(
            @AuthenticationPrincipal User user,
            @PathVariable Long conversationId) {
        return chatService.exportConversationAsHtml(conversationId, user.getId());
    }

    /** 删除会话 */
    @DeleteMapping("/{conversationId}")
    public ApiResponse<Void> deleteConversation(
            @AuthenticationPrincipal User user,
            @PathVariable Long conversationId) {
        chatService.deleteConversation(conversationId, user.getId());
        return ApiResponse.ok("删除成功");
    }
}
