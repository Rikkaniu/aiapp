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
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/send")
    public ApiResponse<Map<String, Object>> sendMessage(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ChatRequest request) {
        try {
        } catch (Exception e) {
        }
    }

    /**
     */
    @GetMapping("/conversations")
        return ApiResponse.success(chatService.getConversations(user.getId()));
    }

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
