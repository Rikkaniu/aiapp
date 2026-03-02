package com.example.aiapp.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Ollama本地AI服务
 * 调用本地运行的Ollama实现完全免费的AI对话
 * Ollama文档：https://ollama.com
 */
@Slf4j
@Service
public class OllamaService {

    @Value("${ollama.base-url}")
    private String baseUrl;

    @Value("${ollama.chat-model}")
    private String chatModel;

    @Value("${ollama.timeout}")
    private int timeout;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 发送对话请求（支持多轮历史）
     *
     * @param messages 历史消息列表，格式: [{"role":"user","content":"..."}, {"role":"assistant","content":"..."}]
     * @return AI回复内容
     */
    public String chat(List<Map<String, String>> messages) {
        try {
            // 构建请求体
            ObjectNode requestBody = objectMapper.createObjectNode();
            requestBody.put("model", chatModel);
            requestBody.put("stream", false);

            ArrayNode messagesNode = requestBody.putArray("messages");
            for (Map<String, String> msg : messages) {
                ObjectNode msgNode = messagesNode.addObject();
                msgNode.put("role", msg.get("role"));
                msgNode.put("content", msg.get("content"));
            }

            String requestJson = objectMapper.writeValueAsString(requestBody);
            log.debug("Ollama请求: {}", requestJson);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/chat"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofMillis(timeout))
                    .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                    .build();

            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString());

            log.debug("Ollama响应状态: {}", response.statusCode());

            if (response.statusCode() == 200) {
                JsonNode responseNode = objectMapper.readTree(response.body());
                return responseNode.path("message").path("content").asText();
            } else {
                log.error("Ollama请求失败，状态码: {}, 响应: {}", response.statusCode(), response.body());
                return "AI服务暂时不可用，请确认Ollama是否正常运行（ollama serve）";
            }

        } catch (Exception e) {
            log.error("调用Ollama失败: {}", e.getMessage());
            return "连接AI服务失败: " + e.getMessage() + "。请确认已启动Ollama（命令: ollama serve）";
        }
    }

    /**
     * 简单单轮对话
     */
    public String simpleChat(String userMessage) {
        return chat(List.of(Map.of("role", "user", "content", userMessage)));
    }

    /**
     * 带系统提示词的对话
     */
    public String chatWithSystem(String systemPrompt, String userMessage) {
        return chat(List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userMessage)
        ));
    }

    /**
     * 检查Ollama服务是否正常运行
     */
    public boolean isAvailable() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/tags"))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }
}
