package com.example.aiapp.service;

import com.example.aiapp.dto.DrawRequest;
import com.example.aiapp.entity.DrawRecord;
import com.example.aiapp.repository.DrawRecordRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.UUID;

/**
 * AI绘画服务 - 使用智谱AI CogView
 * 提供：图片生成、提示词AI优化、删除、收藏
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DrawService {

    private final DrawRecordRepository drawRecordRepository;
    private final OllamaService ollamaService;

    @Value("${zhipu.api-key}")
    private String apiKey;

    @Value("${file.upload-path:./uploads/}")
    private String uploadPath;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30)).build();

    // ========== 生成图片 ==========

    public DrawRecord generateImage(Long userId, DrawRequest request) throws Exception {
        String originalPrompt = request.getPrompt();
        String finalPrompt = applyStyle(originalPrompt, request.getStyle());
        log.info("最终提示词: {}", finalPrompt);

        String remoteUrl = callZhipuApi(finalPrompt, request.getWidth(), request.getHeight());
        log.info("智谱AI返回图片URL: {}", remoteUrl);

        String localFilename = downloadImageToLocal(remoteUrl);

        DrawRecord record = new DrawRecord();
        record.setUserId(userId);
        record.setPrompt(originalPrompt);
        record.setPromptEn(finalPrompt);
        record.setImageUrl("http://localhost:8080/api/draw/image/" + localFilename);
        record.setWidth(request.getWidth());
        record.setHeight(request.getHeight());
        record.setStyle(request.getStyle());
        record.setFavorite(false);

        return drawRecordRepository.save(record);
    }

    // ========== AI优化提示词 ==========

    public String optimizePrompt(String originalPrompt) {
        String systemPrompt = "你是一个专业的AI绘画提示词工程师。\n" +
                "请将用户输入的简单描述优化为详细、专业的绘画提示词。\n" +
                "要求：\n" +
                "1. 保留原始意图\n" +
                "2. 增加画面构图、光线、色彩、风格等细节描述\n" +
                "3. 用中文输出，控制在100字以内\n" +
                "4. 只输出优化后的提示词，不要任何解释\n\n" +
                "用户输入：" + originalPrompt;

        try {
            String result = ollamaService.simpleChat(systemPrompt);
            result = result.trim().replaceAll("^[\"']+|[\"']+$", "");
            log.info("提示词优化: [{}] -> [{}]", originalPrompt, result);
            return result.isEmpty() ? originalPrompt : result;
        } catch (Exception e) {
            log.warn("提示词优化失败: {}", e.getMessage());
            return originalPrompt;
        }
    }

    // ========== 删除绘画记录 ==========

    public void deleteRecord(Long recordId, Long userId) {
        DrawRecord record = drawRecordRepository.findById(recordId)
                .orElseThrow(() -> new RuntimeException("记录不存在"));
        if (!record.getUserId().equals(userId)) throw new RuntimeException("无权删除");

        // 删除本地图片文件
        try {
            String imageUrl = record.getImageUrl();
            String filename = imageUrl.substring(imageUrl.lastIndexOf("/") + 1);
            Path imagePath = Paths.get(uploadPath, "images", filename);
            Files.deleteIfExists(imagePath);
        } catch (Exception e) {
            log.warn("删除图片文件失败: {}", e.getMessage());
        }

        drawRecordRepository.deleteById(recordId);
    }

    // ========== 收藏/取消收藏 ==========

    public boolean toggleFavorite(Long recordId, Long userId) {
        DrawRecord record = drawRecordRepository.findById(recordId)
                .orElseThrow(() -> new RuntimeException("记录不存在"));
        if (!record.getUserId().equals(userId)) throw new RuntimeException("无权操作");

        boolean newStatus = !Boolean.TRUE.equals(record.getFavorite());
        record.setFavorite(newStatus);
        drawRecordRepository.save(record);
        return newStatus;
    }

    // ========== 历史记录 ==========

    public Page<DrawRecord> getHistory(Long userId, int page, int size, boolean onlyFavorite) {
        if (onlyFavorite) {
            return drawRecordRepository
                    .findByUserIdAndFavoriteTrueOrderByCreatedAtDesc(userId, PageRequest.of(page, size));
        }
        return drawRecordRepository.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(page, size));
    }

    public byte[] getImageBytes(String filename) throws Exception {
        if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            throw new RuntimeException("非法文件名");
        }
        Path imagePath = Paths.get(uploadPath, "images", filename);
        if (!Files.exists(imagePath)) throw new RuntimeException("图片不存在: " + filename);
        return Files.readAllBytes(imagePath);
    }

    // ========== 私有方法 ==========

    private String callZhipuApi(String prompt, int width, int height) throws Exception {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", "cogview-3-plus");
        body.put("prompt", prompt);
        body.put("size", mapToZhipuSize(width, height));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://open.bigmodel.cn/api/paas/v4/images/generations"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .timeout(Duration.ofSeconds(120))
                .POST(HttpRequest.BodyPublishers.ofString(
                        objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        log.info("智谱AI响应状态: {}", response.statusCode());

        if (response.statusCode() == 200) {
            JsonNode json = objectMapper.readTree(response.body());
            String url = json.path("data").get(0).path("url").asText();
            if (!url.isBlank()) return url;
            throw new RuntimeException("响应中无图片URL");
        } else if (response.statusCode() == 401) {
            throw new RuntimeException("API Key无效");
        } else {
            throw new RuntimeException("智谱AI错误 " + response.statusCode() + ": " + response.body());
        }
    }

    private String mapToZhipuSize(int width, int height) {
        if (width == height) return "1024x1024";
        if (width > height)  return "1344x768";
        return "768x1344";
    }

    private String downloadImageToLocal(String imageUrl) throws Exception {
        Path imageDir = Paths.get(uploadPath, "images");
        Files.createDirectories(imageDir);
        String filename = UUID.randomUUID().toString().replace("-", "") + ".png";
        Path savePath = imageDir.resolve(filename);

        URL url = new URL(imageUrl);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(60000);
        conn.setRequestProperty("User-Agent", "Mozilla/5.0");
        conn.setInstanceFollowRedirects(true);

        int code = conn.getResponseCode();
        if (code >= 200 && code < 300) {
            try (InputStream in = conn.getInputStream()) {
                long size = Files.copy(in, savePath, StandardCopyOption.REPLACE_EXISTING);
                log.info("图片保存: {} ({}KB)", filename, size / 1024);
                return filename;
            }
        }
        throw new RuntimeException("下载图片失败 HTTP " + code);
    }

    private String applyStyle(String prompt, String style) {
        if (style == null) return prompt + "，高质量，精美，细节丰富";
        return switch (style) {
            case "anime"     -> prompt + "，动漫风格，色彩鲜艳，精美插画，吉卜力风格";
            case "artistic"  -> prompt + "，油画风格，大师之作，艺术感强，高度细腻";
            case "realistic" -> prompt + "，超写实摄影风格，8K超高清，专业单反，细节丰富";
            case "sketch"    -> prompt + "，铅笔素描风格，黑白线条，手绘感，精细";
            default          -> prompt + "，高质量，精美，细节丰富";
        };
    }
}
