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
 * POST /api/draw/generate              生成图片
 */
@Slf4j
@RestController
@RequestMapping("/api/draw")
@RequiredArgsConstructor
public class DrawController {

    private final DrawService drawService;

    @PostMapping("/generate")
    public ApiResponse<DrawRecord> generate(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody DrawRequest request) {
        try {
        } catch (Exception e) {
            log.error("图片生成失败: {}", e.getMessage());
            return ApiResponse.error("图片生成失败: " + e.getMessage());
        }
    }

    @GetMapping("/history")
    public ApiResponse<Page<DrawRecord>> history(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0")  int page,
    }

    @GetMapping("/image/{filename}")
    public ResponseEntity<byte[]> getImage(@PathVariable String filename) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setCacheControl("public, max-age=3600");
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }
}
