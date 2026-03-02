package com.example.aiapp.controller;

import com.example.aiapp.dto.ApiResponse;
import com.example.aiapp.dto.DrawRequest;
import com.example.aiapp.entity.DrawRecord;
import com.example.aiapp.entity.User;
import com.example.aiapp.service.DrawService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AI绘画接口
 * POST /api/draw/generate              生成图片
 * POST /api/draw/optimize              ✅ AI优化提示词
 * GET  /api/draw/history               获取历史
 * DELETE /api/draw/{id}                ✅ 删除记录
 * PUT  /api/draw/{id}/favorite         ✅ 收藏/取消收藏
 * GET  /api/draw/image/{filename}      获取本地图片
 */
@Slf4j
@RestController
@RequestMapping("/api/draw")
@RequiredArgsConstructor
public class DrawController {

    private final DrawService drawService;

    /** 生成图片 */
    @PostMapping("/generate")
    public ApiResponse<DrawRecord> generate(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody DrawRequest request) {
        try {
            return ApiResponse.success("图片生成成功", drawService.generateImage(user.getId(), request));
        } catch (Exception e) {
            log.error("图片生成失败: {}", e.getMessage());
            return ApiResponse.error("图片生成失败: " + e.getMessage());
        }
    }

    /** ✅ AI优化提示词 */
    @PostMapping("/optimize")
    public ApiResponse<Map<String, String>> optimizePrompt(
            @AuthenticationPrincipal User user,
            @RequestBody Map<String, String> body) {
        String prompt = body.get("prompt");
        if (prompt == null || prompt.isBlank()) return ApiResponse.error("提示词不能为空");
        String optimized = drawService.optimizePrompt(prompt);
        return ApiResponse.success(Map.of("optimized", optimized));
    }

    /** 获取历史记录 */
    @GetMapping("/history")
    public ApiResponse<Page<DrawRecord>> history(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "false") boolean favorite) {
        return ApiResponse.success(drawService.getHistory(user.getId(), page, size, favorite));
    }

    /** ✅ 删除绘画记录 */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        try {
            drawService.deleteRecord(id, user.getId());
            return ApiResponse.success("删除成功", null);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /** ✅ 收藏/取消收藏 */
    @PutMapping("/{id}/favorite")
    public ApiResponse<Map<String, Object>> toggleFavorite(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        try {
            boolean isFavorite = drawService.toggleFavorite(id, user.getId());
            return ApiResponse.success(Map.of("favorite", isFavorite));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /** 返回本地图片 */
    @GetMapping("/image/{filename}")
    public ResponseEntity<byte[]> getImage(@PathVariable String filename) {
        try {
            byte[] bytes = drawService.getImageBytes(filename);
            MediaType type = filename.toLowerCase().endsWith(".png")
                    ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(type);
            headers.setContentLength(bytes.length);
            headers.setCacheControl("public, max-age=3600");
            return ResponseEntity.ok().headers(headers).body(bytes);
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }
}
