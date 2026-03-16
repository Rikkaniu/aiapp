package com.example.aiapp.repository;

import com.example.aiapp.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {
    List<Message> findByConversationIdOrderByCreatedAtAsc(Long conversationId);
    void deleteByConversationId(Long conversationId);
    // ✅ Bug3修复：StatsController需要此方法统计消息总数
    long countByConversationIdIn(List<Long> conversationIds);
}
