package com.example.aiapp.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI绘画记录实体
 * 记录每次绘画的提示词和生成结果
 */
@Data
@Entity
@Table(name = "draw_record")
public class DrawRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String prompt;

    @Column(name = "prompt_en", columnDefinition = "TEXT")
    private String promptEn;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column
    private Integer width = 512;

    @Column
    private Integer height = 512;

    @Column(length = 50)
    private String style = "realistic";

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}
