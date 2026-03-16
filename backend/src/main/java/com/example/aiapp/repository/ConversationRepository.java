package com.example.aiapp.repository;

import com.example.aiapp.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {
    List<Conversation> findByUserIdOrderByUpdatedAtDesc(Long userId);
    void deleteByIdAndUserId(Long id, Long userId);
    // ✅ Bug2修复：StatsController需要此方法
    long countByUserId(Long userId);
}
