package com.example.aiapp.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 发送消息请求DTO
 */
@Data
public class ChatRequest {
    /**
     * 所属会话ID（为null则创建新会话）
     */
    private Long conversationId;

    @NotBlank(message = "消息内容不能为空")
    private String message;

    /**
     * 是否使用知识库
     */
    private boolean useKnowledgeBase = false;

    /**
     * 知识库ID（useKnowledgeBase=true时必填）
     */
    private Long kbId;
}
