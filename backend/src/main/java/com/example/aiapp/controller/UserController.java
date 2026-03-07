package com.example.aiapp.controller;

import com.example.aiapp.dto.ApiResponse;
import com.example.aiapp.entity.User;
import com.example.aiapp.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 用户个人资料接口
 * GET    /api/user/profile       获取资料
 * PUT    /api/user/profile       更新昵称/邮箱
 * PUT    /api/user/password      修改密码
 * PUT    /api/user/avatar        更新头像
 */
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /** 获取个人资料 */
    @GetMapping("/profile")
    public ApiResponse<Map<String, Object>> getProfile(@AuthenticationPrincipal User user) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", user.getId());
        data.put("username", user.getUsername());
        data.put("email", user.getEmail());
        data.put("avatar", user.getAvatar());
        data.put("role", user.getRole());
        data.put("createdAt", user.getCreatedAt());
        return ApiResponse.success(data);
    }

    /** 更新邮箱 */
    @PutMapping("/profile")
    public ApiResponse<Void> updateProfile(
            @AuthenticationPrincipal User user,
            @RequestBody Map<String, String> body) {
        String email = body.get("email");
        if (email != null && !email.isBlank()) {
            user.setEmail(email);
            userRepository.save(user);
        }
        return ApiResponse.success("更新成功", null);
    }

    /** 修改密码 */
    @PutMapping("/password")
    public ApiResponse<Void> changePassword(
            @AuthenticationPrincipal User user,
            @RequestBody Map<String, String> body) {
        String oldPassword = body.get("oldPassword");
        String newPassword = body.get("newPassword");

        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            return ApiResponse.error(400, "原密码错误");
        }
        if (newPassword == null || newPassword.length() < 6) {
            return ApiResponse.error(400, "新密码至少6位");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        return ApiResponse.success("密码修改成功", null);
    }

    /** 更新头像（存头像文字/emoji，前端选择） */
    @PutMapping("/avatar")
    public ApiResponse<Void> updateAvatar(
            @AuthenticationPrincipal User user,
            @RequestBody Map<String, String> body) {
        String avatar = body.get("avatar");
        if (avatar != null) {
            user.setAvatar(avatar);
            userRepository.save(user);
        }
        return ApiResponse.success("头像更新成功", null);
    }
}
