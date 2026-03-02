package com.example.aiapp.service;

import com.example.aiapp.entity.KnowledgeBase;
import com.example.aiapp.entity.KnowledgeDoc;
import com.example.aiapp.repository.KnowledgeBaseRepository;
import com.example.aiapp.repository.KnowledgeDocRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 知识库服务（RAG）
 * v2新增：支持PDF文件上传解析
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private final KnowledgeBaseRepository kbRepository;
    private final KnowledgeDocRepository docRepository;

    private static final int CHUNK_SIZE = 500;
    private static final int MAX_CHUNKS = 5;

    public KnowledgeBase createKnowledgeBase(Long userId, String name, String description) {
        KnowledgeBase kb = new KnowledgeBase();
        kb.setUserId(userId);
        kb.setName(name);
        kb.setDescription(description);
        return kbRepository.save(kb);
    }

    public List<KnowledgeBase> getUserKnowledgeBases(Long userId) {
        return kbRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public void deleteKnowledgeBase(Long kbId, Long userId) {
        KnowledgeBase kb = kbRepository.findById(kbId)
                .orElseThrow(() -> new RuntimeException("知识库不存在"));
        if (!kb.getUserId().equals(userId)) throw new RuntimeException("无权删除");
        docRepository.deleteByKbId(kbId);
        kbRepository.deleteById(kbId);
    }

    /**
     * ✅ 上传文档（支持 txt / md / pdf）
     */
    @Transactional
    public int uploadDocument(Long kbId, Long userId, MultipartFile file) throws Exception {
        KnowledgeBase kb = kbRepository.findById(kbId)
                .orElseThrow(() -> new RuntimeException("知识库不存在"));
        if (!kb.getUserId().equals(userId)) throw new RuntimeException("无权上传");

        String filename = file.getOriginalFilename();
        if (filename == null) throw new RuntimeException("文件名为空");

        String content;
        String lowerName = filename.toLowerCase();

        if (lowerName.endsWith(".pdf")) {
            // ✅ PDF解析：使用Apache PDFBox
            content = extractPdfText(file);
            log.info("PDF解析完成，文件: {}，字符数: {}", filename, content.length());
        } else if (lowerName.endsWith(".txt") || lowerName.endsWith(".md")) {
            // TXT/MD直接读取
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
                content = reader.lines().collect(Collectors.joining("\n"));
            }
        } else {
            throw new RuntimeException("不支持的文件格式，请上传 .txt / .md / .pdf 文件");
        }

        if (content.isBlank()) throw new RuntimeException("文件内容为空或无法解析");

        List<String> chunks = splitIntoChunks(content);
        log.info("文件 {} 分成 {} 个块", filename, chunks.size());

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

        kb.setDocCount(docRepository.countByKbId(kbId));
        kbRepository.save(kb);
        return chunks.size();
    }

    /**
     * ✅ PDF文本提取
     */
    private String extractPdfText(MultipartFile file) throws Exception {
        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String text = stripper.getText(document);
            // 清理多余空白
            return text.replaceAll("\\r\\n", "\n")
                       .replaceAll("\\r", "\n")
                       .replaceAll(" {3,}", "  ")
                       .trim();
        }
    }

    public List<Map<String, Object>> getDocuments(Long kbId) {
        List<KnowledgeDoc> docs = docRepository.findByKbId(kbId);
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

    /** RAG检索核心 */
    public String retrieveContext(Long kbId, String question) {
        List<String> keywords = extractKeywords(question);
        if (keywords.isEmpty()) return "";

        Set<KnowledgeDoc> matchedDocs = new LinkedHashSet<>();
        for (String keyword : keywords) {
            if (keyword.length() >= 2) {
                matchedDocs.addAll(docRepository.searchByKeyword(kbId, keyword));
            }
        }

        List<KnowledgeDoc> ranked = rankByRelevance(new ArrayList<>(matchedDocs), keywords);
        StringBuilder context = new StringBuilder();
        int count = Math.min(MAX_CHUNKS, ranked.size());
        for (int i = 0; i < count; i++) {
            context.append(ranked.get(i).getContent()).append("\n\n");
        }
        return context.toString().trim();
    }

    private List<String> splitIntoChunks(String text) {
        List<String> chunks = new ArrayList<>();
        String[] paragraphs = text.split("\n\n+");
        StringBuilder currentChunk = new StringBuilder();
        for (String para : paragraphs) {
            if (para.isBlank()) continue;
            if (currentChunk.length() + para.length() > CHUNK_SIZE && currentChunk.length() > 0) {
                chunks.add(currentChunk.toString().trim());
                currentChunk = new StringBuilder();
            }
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
        if (currentChunk.length() > 0) chunks.add(currentChunk.toString().trim());
        return chunks;
    }

    private List<String> extractKeywords(String text) {
        Set<String> stopWords = Set.of("的", "了", "是", "在", "有", "和", "与", "或", "如何",
                "怎么", "什么", "请", "帮", "我", "你", "这", "那", "哪", "吗", "呢", "啊");
        List<String> keywords = new ArrayList<>();
        String[] words = text.split("[\\s\\uff0c\\u3002\\uff01\\uff1f\\u3001\\uff1a\\uff1b\\u201c\\u201d\\u2018\\u2019\\u3010\\u3011\\u300a\\u300b()\\uff08\\uff09]+");
        for (String word : words) {
            word = word.trim();
            if (word.length() >= 2 && !stopWords.contains(word)) keywords.add(word);
        }
        return keywords.stream().distinct().limit(10).collect(Collectors.toList());
    }

    private List<KnowledgeDoc> rankByRelevance(List<KnowledgeDoc> docs, List<String> keywords) {
        return docs.stream()
                .sorted((a, b) -> Integer.compare(
                        calculateScore(b.getContent(), keywords),
                        calculateScore(a.getContent(), keywords)))
                .collect(Collectors.toList());
    }

    private int calculateScore(String content, List<String> keywords) {
        int score = 0;
        for (String kw : keywords) {
            int idx = 0;
            while ((idx = content.indexOf(kw, idx)) != -1) { score += kw.length(); idx += kw.length(); }
        }
        return score;
    }
}
