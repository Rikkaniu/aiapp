package com.example.aiapp.repository;

import com.example.aiapp.entity.KnowledgeDoc;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface KnowledgeDocRepository extends JpaRepository<KnowledgeDoc, Long> {

    List<KnowledgeDoc> findByKbId(Long kbId);

    void deleteByKbId(Long kbId);

    /**
     * 关键词检索：从指定知识库中搜索包含关键词的文档块（RAG核心）
     */
    @Query("SELECT d FROM KnowledgeDoc d WHERE d.kbId = :kbId AND d.content LIKE %:keyword%")
    List<KnowledgeDoc> searchByKeyword(@Param("kbId") Long kbId, @Param("keyword") String keyword);

    /**
     * 多关键词检索，取前N条最相关的文档块
     */
    @Query(value = "SELECT * FROM knowledge_doc WHERE kb_id = :kbId " +
            "AND (content LIKE %:kw1% OR content LIKE %:kw2% OR content LIKE %:kw3%) " +
            "ORDER BY CHAR_LENGTH(content) ASC LIMIT :limit",
            nativeQuery = true)
    List<KnowledgeDoc> searchByKeywords(@Param("kbId") Long kbId,
                                         @Param("kw1") String kw1,
                                         @Param("kw2") String kw2,
                                         @Param("kw3") String kw3,
                                         @Param("limit") int limit);

    int countByKbId(Long kbId);
}
