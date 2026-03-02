package com.example.aiapp.service;

import com.example.aiapp.entity.KnowledgeBase;
import com.example.aiapp.entity.KnowledgeDoc;
import com.example.aiapp.repository.KnowledgeBaseRepository;
import com.example.aiapp.repository.KnowledgeDocRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 知识库服务（RAG - Retrieval Augmented Generation）
 *
 * 工作原理：
 * 1. 上传文档 → 按段落分块存储
 * 2. 用户提问 → 提取关键词 → 检索相关文档块
 * 3. 将检索到的内容注入到AI提示词中 → AI给出基于知识库的精准回答
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private final KnowledgeBaseRepository kbRepository;
    private final KnowledgeDocRepository docRepository;

    // 每个文档块的最大字符数
    private static final int CHUNK_SIZE = 500;
    // 每次检索返回的最大文档块数
    private static final int MAX_CHUNKS = 5;

    // ========== 知识库管理 ==========

    /**
     * 创建知识库
     */
    public KnowledgeBase createKnowledgeBase(Long userId, String name, String description) {
        KnowledgeBase kb = new KnowledgeBase();
        kb.setUserId(userId);
        kb.setName(name);
        kb.setDescription(description);
        return kbRepository.save(kb);
    }

    /**
     * 获取用户所有知识库
     */
    public List<KnowledgeBase> getUserKnowledgeBases(Long userId) {
        return kbRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    /**
     * 删除知识库及其所有文档
     */
    @Transactional
    public void deleteKnowledgeBase(Long kbId, Long userId) {
        KnowledgeBase kb = kbRepository.findById(kbId)
                .orElseThrow(() -> new RuntimeException("知识库不存在"));
        if (!kb.getUserId().equals(userId)) {
            throw new RuntimeException("无权删除该知识库");
        }
        docRepository.deleteByKbId(kbId);
        kbRepository.deleteById(kbId);
    }

    // ========== 文档管理 ==========

    /**
     * 上传并解析文档（支持 .txt / .md 文件）
     * 将文档内容分块存储，用于后续RAG检索
     */
    @Transactional
    public int uploadDocument(Long kbId, Long userId, MultipartFile file) throws Exception {
        // 权限校验
        KnowledgeBase kb = kbRepository.findById(kbId)
                .orElseThrow(() -> new RuntimeException("知识库不存在"));
        if (!kb.getUserId().equals(userId)) {
            throw new RuntimeException("无权上传到该知识库");
        }

        String filename = file.getOriginalFilename();
        String content;

        // 读取文件内容
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            content = reader.lines().collect(Collectors.joining("\n"));
        }

        if (content.isBlank()) {
            throw new RuntimeException("文件内容为空");
        }

        // 文本分块
        List<String> chunks = splitIntoChunks(content);
        log.info("文件 {} 分成 {} 个块", filename, chunks.size());

        // 保存每个文档块
        List<KnowledgeDoc> docs = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            KnowledgeDoc doc = new KnowledgeDoc();
            doc.setKbId(kbId);
            doc.setFilename(filename);
            doc.setContent(chunks.get(i));
            doc.setChunkIndex(i);
            doc.setWordCount(chunks.get(i).length());
            docs.add(doc);
        }
        docRepository.saveAll(docs);

        // 更新知识库文档计数
        kb.setDocCount(docRepository.countByKbId(kbId));
        kbRepository.save(kb);

        return chunks.size();
    }

    /**
     * 获取知识库所有文档（不含内容，只显示文件名）
     */
    public List<Map<String, Object>> getDocuments(Long kbId) {
        List<KnowledgeDoc> docs = docRepository.findByKbId(kbId);

        // 按文件名分组，返回文件列表
        Map<String, Long> fileChunkCount = new LinkedHashMap<>();
        for (KnowledgeDoc doc : docs) {
            fileChunkCount.merge(doc.getFilename(), 1L, Long::sum);
        }

        List<Map<String, Object>> result = new ArrayList<>();
        fileChunkCount.forEach((name, count) -> {
            Map<String, Object> item = new HashMap<>();
            item.put("filename", name);
            item.put("chunkCount", count);
            result.add(item);
        });
        return result;
    }

    // ========== RAG检索核心 ==========

    /**
     * 根据用户问题检索相关文档内容
     * 使用关键词匹配算法（适合毕业设计展示，无需额外依赖）
     *
     * @param kbId      知识库ID
     * @param question  用户问题
     * @return 拼接后的相关文档内容（作为AI上下文）
     */
    public String retrieveContext(Long kbId, String question) {
        // 1. 提取问题中的关键词
        List<String> keywords = extractKeywords(question);
        if (keywords.isEmpty()) {
            return "";
        }

        log.info("RAG检索关键词: {}", keywords);

        // 2. 使用关键词在知识库中检索
        Set<KnowledgeDoc> matchedDocs = new LinkedHashSet<>();

        for (String keyword : keywords) {
            if (keyword.length() >= 2) { // 至少2个字的关键词才检索
                List<KnowledgeDoc> results = docRepository.searchByKeyword(kbId, keyword);
                matchedDocs.addAll(results);
            }
        }

        // 3. 按相关度排序（包含更多关键词的块排前面）
        List<KnowledgeDoc> ranked = rankByRelevance(new ArrayList<>(matchedDocs), keywords);

        // 4. 取前N个最相关的块拼接成上下文
        StringBuilder context = new StringBuilder();
        int count = Math.min(MAX_CHUNKS, ranked.size());
        for (int i = 0; i < count; i++) {
            context.append(ranked.get(i).getContent());
            context.append("\n\n");
        }

        log.info("RAG检索到 {} 个相关文档块", count);
        return context.toString().trim();
    }

    // ========== 私有辅助方法 ==========

    /**
     * 将长文本按段落分块（智能分割）
     */
    private List<String> splitIntoChunks(String text) {
        List<String> chunks = new ArrayList<>();

        // 先按段落分割
        String[] paragraphs = text.split("\n\n+");

        StringBuilder currentChunk = new StringBuilder();
        for (String para : paragraphs) {
            if (para.isBlank()) continue;

            // 如果当前块加上新段落超过限制，保存当前块并开始新块
            if (currentChunk.length() + para.length() > CHUNK_SIZE && currentChunk.length() > 0) {
                chunks.add(currentChunk.toString().trim());
                currentChunk = new StringBuilder();
            }

            // 如果单个段落就超过限制，按句子分割
            if (para.length() > CHUNK_SIZE) {
                String[] sentences = para.split("[。！？.!?]");
                for (String sentence : sentences) {
                    if (sentence.isBlank()) continue;
                    if (currentChunk.length() + sentence.length() > CHUNK_SIZE) {
                        if (currentChunk.length() > 0) {
                            chunks.add(currentChunk.toString().trim());
                            currentChunk = new StringBuilder();
                        }
                    }
                    currentChunk.append(sentence).append("。");
                }
            } else {
                currentChunk.append(para).append("\n");
            }
        }

        if (currentChunk.length() > 0) {
            chunks.add(currentChunk.toString().trim());
        }

        return chunks;
    }

    /**
     * 简单关键词提取
     * 去除常见停用词，提取有意义的词汇
     */
    private List<String> extractKeywords(String text) {
        // 中文停用词
        Set<String> stopWords = Set.of(
                "的", "了", "是", "在", "有", "和", "与", "或", "但", "如果",
                "怎么", "什么", "如何", "为什么", "请", "帮", "我", "你", "他",
                "这", "那", "哪", "吗", "呢", "啊", "吧", "嗯", "好"
        );

        List<String> keywords = new ArrayList<>();

        // 按常见分隔符分词（简单策略）
        String[] words = text.split("[\\s，。！？、：；\"'【】《》()（）]+");
        for (String word : words) {
            word = word.trim();
            if (word.length() >= 2 && !stopWords.contains(word)) {
                keywords.add(word);
            }
        }

        // 同时将整个问题的2-4字连续子串也作为关键词
        if (text.length() >= 4) {
            for (int i = 0; i <= text.length() - 3; i++) {
                String substr = text.substring(i, Math.min(i + 4, text.length()));
                if (!stopWords.contains(substr) && substr.length() >= 2) {
                    keywords.add(substr);
                }
            }
        }

        // 去重并限制数量
        return keywords.stream().distinct().limit(10).collect(Collectors.toList());
    }

    /**
     * 按相关度排序文档块
     * 包含更多关键词的文档块排在前面
     */
    private List<KnowledgeDoc> rankByRelevance(List<KnowledgeDoc> docs, List<String> keywords) {
        return docs.stream()
                .sorted((a, b) -> {
                    int scoreA = calculateScore(a.getContent(), keywords);
                    int scoreB = calculateScore(b.getContent(), keywords);
                    return Integer.compare(scoreB, scoreA); // 降序
                })
                .collect(Collectors.toList());
    }

    /**
     * 计算文档块与关键词的匹配分数
     */
    private int calculateScore(String content, List<String> keywords) {
        int score = 0;
        for (String keyword : keywords) {
            // 关键词越长，权重越高
            int count = countOccurrences(content, keyword);
            score += count * keyword.length();
        }
        return score;
    }

    /**
     * 统计字符串在文本中出现的次数
     */
    private int countOccurrences(String text, String keyword) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(keyword, index)) != -1) {
            count++;
            index += keyword.length();
        }
        return count;
    }
}
