package com.example.aiapp.controller;

import com.example.aiapp.dto.ApiResponse;
import com.example.aiapp.entity.Conversation;
import com.example.aiapp.entity.User;
import com.example.aiapp.repository.ConversationRepository;
import com.example.aiapp.repository.DrawRecordRepository;
import com.example.aiapp.repository.KnowledgeBaseRepository;
import com.example.aiapp.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据统计接口
 * GET /api/stats  获取当前用户统计数据
 */
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final DrawRecordRepository drawRecordRepository;
    private final KnowledgeBaseRepository kbRepository;

    @GetMapping
    public ApiResponse<Map<String, Object>> getStats(@AuthenticationPrincipal User user) {
        Long userId = user.getId();

        // 对话会话数
        long convCount = conversationRepository.countByUserId(userId);

        // 消息总数（所有会话的消息）
        List<Conversation> convs = conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId);
        List<Long> convIds = convs.stream().map(c -> c.getId()).toList();
        long msgCount = convIds.isEmpty() ? 0 : messageRepository.countByConversationIdIn(convIds);

        // 绘画数量
        long drawCount = drawRecordRepository.countByUserId(userId);

        // 收藏绘画数
        long favoriteCount = drawRecordRepository
                .findByUserIdAndFavoriteTrueOrderByCreatedAtDesc(userId,
                        org.springframework.data.domain.PageRequest.of(0, 1))
                .getTotalElements();

        // 知识库数量
        long kbCount = kbRepository.findByUserIdOrderByCreatedAtDesc(userId).size();

        // 最近5条对话
        List<Map<String, Object>> recentConvs = convs.stream().limit(5).map(c -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", c.getId());
            m.put("title", c.getTitle());
            m.put("updatedAt", c.getUpdatedAt());
            return m;
        }).toList();

        Map<String, Object> data = new HashMap<>();
        data.put("convCount", convCount);
        data.put("msgCount", msgCount);
        data.put("drawCount", drawCount);
        data.put("favoriteCount", favoriteCount);
        data.put("kbCount", kbCount);
        data.put("recentConvs", recentConvs);
        data.put("username", user.getUsername());

        return ApiResponse.success(data);
    }
}
