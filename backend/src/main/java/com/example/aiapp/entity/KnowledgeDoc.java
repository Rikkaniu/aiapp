package com.example.aiapp.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识文档实体
 * 存储文档的文本内容（按段落分块存储，用于RAG检索）
 */
@Data
@Entity
@Table(name = "knowledge_doc")
public class KnowledgeDoc {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "kb_id", nullable = false)
    private Long kbId;

    @Column(nullable = false, length = 200)
    private String filename;

    @Column(columnDefinition = "LONGTEXT")
    private String content;

    @Column(name = "chunk_index")
    private Integer chunkIndex = 0;

    @Column(name = "word_count")
    private Integer wordCount = 0;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}
