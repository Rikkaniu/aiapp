package com.example.aiapp.controller;

import com.example.aiapp.dto.ApiResponse;
import com.example.aiapp.entity.KnowledgeBase;
import com.example.aiapp.entity.User;
import com.example.aiapp.service.KnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 知识库接口
 * GET    /api/kb                      获取知识库列表
 * POST   /api/kb                      创建知识库
 * DELETE /api/kb/{kbId}               删除知识库
 * POST   /api/kb/{kbId}/upload        上传文档（支持 txt / md / pdf）
 * GET    /api/kb/{kbId}/docs          获取文档列表
 */
@RestController
@RequestMapping("/api/kb")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    /** 获取用户所有知识库 */
    @GetMapping
    public ApiResponse<List<KnowledgeBase>> list(@AuthenticationPrincipal User user) {
        return ApiResponse.success(knowledgeService.getUserKnowledgeBases(user.getId()));
    }

    /** 创建知识库 */
    @PostMapping
    public ApiResponse<KnowledgeBase> create(
            @AuthenticationPrincipal User user,
            @RequestParam String name,
            @RequestParam(required = false) String description) {
        try {
            KnowledgeBase kb = knowledgeService.createKnowledgeBase(user.getId(), name, description);
            return ApiResponse.success("知识库创建成功", kb);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /** 删除知识库 */
    @DeleteMapping("/{kbId}")
    public ApiResponse<Void> delete(
            @AuthenticationPrincipal User user,
            @PathVariable Long kbId) {
        try {
            knowledgeService.deleteKnowledgeBase(kbId, user.getId());
            return ApiResponse.success("删除成功", null);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 上传文档到知识库
     * ✅ Bug5修复：原来只允许.txt/.md，现在加入.pdf支持
     */
    @PostMapping("/{kbId}/upload")
    public ApiResponse<Map<String, Object>> upload(
            @AuthenticationPrincipal User user,
            @PathVariable Long kbId,
            @RequestParam("file") MultipartFile file) {
        try {
            String filename = file.getOriginalFilename();
            if (filename == null) {
                return ApiResponse.error(400, "文件名为空");
            }
            String lower = filename.toLowerCase();
            // ✅ 修复：增加 .pdf 支持
            if (!lower.endsWith(".txt") && !lower.endsWith(".md") && !lower.endsWith(".pdf")) {
                return ApiResponse.error(400, "目前只支持 .txt、.md 和 .pdf 格式文件");
            }

            int chunkCount = knowledgeService.uploadDocument(kbId, user.getId(), file);
            return ApiResponse.success("上传成功",
                    Map.of("filename", filename, "chunkCount", chunkCount));
        } catch (Exception e) {
            return ApiResponse.error("上传失败: " + e.getMessage());
        }
    }

    /** 获取知识库文档列表 */
    @GetMapping("/{kbId}/docs")
    public ApiResponse<List<Map<String, Object>>> getDocs(
            @AuthenticationPrincipal User user,
            @PathVariable Long kbId) {
        return ApiResponse.success(knowledgeService.getDocuments(kbId));
    }
}
