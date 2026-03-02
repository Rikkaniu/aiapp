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
 * 对话接口
 * POST /api/chat/send              普通发送（完整回复）
 * POST /api/chat/stream            流式发送（SSE打字机效果）✅新增
 * GET  /api/chat/conversations     会话列表
 * GET  /api/chat/{id}/messages     消息历史
 * GET  /api/chat/{id}/export       导出对话（HTML格式）✅新增
 * DELETE /api/chat/{id}            删除会话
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
        try {
            return ApiResponse.success(chatService.sendMessage(user.getId(), request));
        } catch (Exception e) {
            return ApiResponse.error("发送失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 流式发送消息（SSE - Server-Sent Events）
     * 前端用 EventSource 或 fetch+ReadableStream 接收
     * 实现打字机逐字输出效果
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamMessage(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(120_000L); // 120秒超时
        chatService.sendMessageStream(user.getId(), request, emitter);
        return emitter;
    }

    /** 获取会话列表 */
    @GetMapping("/conversations")
    public ApiResponse<List<Conversation>> getConversations(@AuthenticationPrincipal User user) {
        return ApiResponse.success(chatService.getConversations(user.getId()));
    }

    /** 获取消息历史 */
    @GetMapping("/{conversationId}/messages")
    public ApiResponse<List<Message>> getMessages(
            @AuthenticationPrincipal User user,
            @PathVariable Long conversationId) {
        try {
            return ApiResponse.success(chatService.getMessages(conversationId, user.getId()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * ✅ 导出对话为HTML（浏览器可直接打印为PDF）
     */
    @GetMapping(value = "/{conversationId}/export", produces = MediaType.TEXT_HTML_VALUE)
    public String exportConversation(
            @AuthenticationPrincipal User user,
            @PathVariable Long conversationId) {
        try {
            return chatService.exportConversationAsHtml(conversationId, user.getId());
        } catch (Exception e) {
            return "<html><body><h2>导出失败: " + e.getMessage() + "</h2></body></html>";
        }
    }

    /** 删除会话 */
    @DeleteMapping("/{conversationId}")
    public ApiResponse<Void> deleteConversation(
            @AuthenticationPrincipal User user,
            @PathVariable Long conversationId) {
        try {
            chatService.deleteConversation(conversationId, user.getId());
            return ApiResponse.success("删除成功", null);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
