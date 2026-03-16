package com.example.aiapp.repository;

import com.example.aiapp.entity.DrawRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DrawRecordRepository extends JpaRepository<DrawRecord, Long> {
    Page<DrawRecord> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
    Page<DrawRecord> findByUserIdAndFavoriteTrueOrderByCreatedAtDesc(Long userId, Pageable pageable);
    long countByUserId(Long userId);
}