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

/**
 * AI绘画接口
 * POST /api/draw/generate          生成图片
 * GET  /api/draw/history           获取历史记录
 * GET  /api/draw/image/{filename}  【新增】直接访问本地图片（关键修复）
 */
@Slf4j
@RestController
@RequestMapping("/api/draw")
@RequiredArgsConstructor
public class DrawController {

    private final DrawService drawService;

    /**
     * 生成AI图片
     */
    @PostMapping("/generate")
    public ApiResponse<DrawRecord> generate(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody DrawRequest request) {
        try {
            DrawRecord record = drawService.generateImage(user.getId(), request);
            return ApiResponse.success("图片生成成功", record);
        } catch (Exception e) {
            log.error("图片生成失败: {}", e.getMessage());
            return ApiResponse.error("图片生成失败: " + e.getMessage());
        }
    }

    /**
     * 获取绘画历史
     */
    @GetMapping("/history")
    public ApiResponse<Page<DrawRecord>> history(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ApiResponse.success(drawService.getHistory(user.getId(), page, size));
    }

    /**
     * 【关键修复】直接提供本地图片访问
     * 前端图片URL格式为 /api/draw/image/{filename}
     * 后端把图片字节直接返回给浏览器，完全绕过外网访问
     */
    @GetMapping("/image/{filename}")
    public ResponseEntity<byte[]> getImage(@PathVariable String filename) {
        try {
            byte[] imageBytes = drawService.getImageBytes(filename);
            HttpHeaders headers = new HttpHeaders();
            // 根据文件扩展名自动判断Content-Type，png/jpg都能正确显示
            MediaType mediaType = filename.toLowerCase().endsWith(".png")
                    ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
            headers.setContentType(mediaType);
            headers.setContentLength(imageBytes.length);
            headers.setCacheControl("public, max-age=3600");
            return ResponseEntity.ok().headers(headers).body(imageBytes);
        } catch (Exception e) {
            log.warn("图片读取失败: {}", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }
}
