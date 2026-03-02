package com.example.aiapp.repository;

import com.example.aiapp.entity.KnowledgeBase;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface KnowledgeBaseRepository extends JpaRepository<KnowledgeBase, Long> {
    List<KnowledgeBase> findByUserIdOrderByCreatedAtDesc(Long userId);
}
