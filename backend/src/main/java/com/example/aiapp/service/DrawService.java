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
 * AI绘画服务 - 使用智谱AI CogView模型
 * 官网：https://open.bigmodel.cn
 * 模型：cogview-3-plus（最新，质量最高）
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
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    /**
     * 生成AI图片
     * 流程：提示词 → (中文则翻译) → 调用智谱CogView → 下载图片到本地 → 返回localhost地址
     */
    public DrawRecord generateImage(Long userId, DrawRequest request) throws Exception {
        String originalPrompt = request.getPrompt();

        // 智谱CogView支持中文提示词，无需翻译也可以
        // 但翻译成英文通常效果更好，两种都支持
        String finalPrompt = applyStyle(originalPrompt, request.getStyle());
        log.info("最终提示词: {}", finalPrompt);

        // 调用智谱AI获取图片URL
        String remoteUrl = callZhipuApi(finalPrompt, request.getWidth(), request.getHeight());
        log.info("智谱AI返回图片URL: {}", remoteUrl);

        // 下载到本地（前端访问localhost，速度快稳定）
        String localFilename = downloadImageToLocal(remoteUrl);

        DrawRecord record = new DrawRecord();
        record.setUserId(userId);
        record.setPrompt(originalPrompt);
        record.setPromptEn(finalPrompt);
        record.setImageUrl("http://localhost:8080/api/draw/image/" + localFilename);
        record.setWidth(request.getWidth());
        record.setHeight(request.getHeight());
        record.setStyle(request.getStyle());

        return drawRecordRepository.save(record);
    }

    /**
     * 调用智谱AI图片生成接口
     * 文档：https://open.bigmodel.cn/dev/api/image-model/cogview
     */
    private String callZhipuApi(String prompt, int width, int height) throws Exception {
        // 构建请求体
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", "cogview-3-plus");   // 最新模型，质量最好
        body.put("prompt", prompt);

        // 智谱支持的尺寸规格
        String size = mapToZhipuSize(width, height);
        body.put("size", size);

        String requestJson = objectMapper.writeValueAsString(body);
        log.info("智谱AI请求体: {}", requestJson);

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create("https://open.bigmodel.cn/api/paas/v4/images/generations"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .timeout(Duration.ofSeconds(120))
                .POST(HttpRequest.BodyPublishers.ofString(requestJson, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(httpRequest,
                HttpResponse.BodyHandlers.ofString());

        log.info("智谱AI响应状态: {}", response.statusCode());
        log.debug("智谱AI响应内容: {}", response.body());

        if (response.statusCode() == 200) {
            JsonNode json = objectMapper.readTree(response.body());
            // 响应格式: {"data": [{"url": "https://..."}]}
            JsonNode data = json.path("data");
            if (data.isArray() && data.size() > 0) {
                String imageUrl = data.get(0).path("url").asText();
                if (!imageUrl.isBlank()) return imageUrl;
            }
            throw new RuntimeException("响应中无图片URL: " + response.body());

        } else if (response.statusCode() == 401) {
            throw new RuntimeException("API Key 无效，请检查配置");
        } else if (response.statusCode() == 429) {
            throw new RuntimeException("调用频率超限，请稍后重试");
        } else {
            throw new RuntimeException("智谱AI错误 " + response.statusCode() + ": " + response.body());
        }
    }

    /**
     * 将宽高映射到智谱支持的尺寸规格
     * 支持：1024x1024, 768x1344, 864x1152, 1344x768, 1152x864, 1440x720, 720x1440
     */
    private String mapToZhipuSize(int width, int height) {
        if (width == height)        return "1024x1024";
        if (width > height)         return "1344x768";   // 横版
        return "768x1344";                               // 竖版
    }

    /**
     * 下载图片到本地
     */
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
        } else {
            throw new RuntimeException("下载图片失败 HTTP " + code);
        }
    }

    public Page<DrawRecord> getHistory(Long userId, int page, int size) {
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

    /**
     * 根据风格添加提示词后缀（中英文混合，智谱都支持）
     */
    private String applyStyle(String prompt, String style) {
        return switch (style) {
            case "anime"     -> prompt + "，动漫风格，色彩鲜艳，精美插画，吉卜力风格";
            case "artistic"  -> prompt + "，油画风格，大师之作，艺术感强，高度细腻";
            case "realistic" -> prompt + "，超写实摄影风格，8K超高清，专业单反，细节丰富";
            case "sketch"    -> prompt + "，铅笔素描风格，黑白线条，手绘感，精细";
            default          -> prompt + "，高质量，精美，细节丰富";
        };
    }
}
