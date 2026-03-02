package com.example.aiapp.controller;

import com.example.aiapp.dto.ApiResponse;
import com.example.aiapp.dto.ChatRequest;
import com.example.aiapp.entity.Conversation;
import com.example.aiapp.entity.Message;
import com.example.aiapp.entity.User;
import com.example.aiapp.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 对话接口
 * POST   /api/chat/send              发送消息
 * GET    /api/chat/conversations     获取会话列表
 * GET    /api/chat/{convId}/messages 获取消息历史
 * DELETE /api/chat/{convId}          删除会话
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    /**
     * 发送消息并获取AI回复
     */
    @PostMapping("/send")
    public ApiResponse<Map<String, Object>> sendMessage(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ChatRequest request) {
        try {
            Map<String, Object> result = chatService.sendMessage(user.getId(), request);
            return ApiResponse.success(result);
        } catch (Exception e) {
            return ApiResponse.error("发送消息失败: " + e.getMessage());
        }
    }

    /**
     * 获取当前用户所有会话（按更新时间倒序）
     */
    @GetMapping("/conversations")
    public ApiResponse<List<Conversation>> getConversations(
            @AuthenticationPrincipal User user) {
        return ApiResponse.success(chatService.getConversations(user.getId()));
    }

    /**
     * 获取指定会话的完整消息历史
     */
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
     * 删除会话
     */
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
