package com.example.aiapp.controller;

import com.example.aiapp.dto.ApiResponse;
import com.example.aiapp.dto.LoginRequest;
import com.example.aiapp.dto.RegisterRequest;
import com.example.aiapp.entity.User;
import com.example.aiapp.service.UserService;
import com.example.aiapp.util.JwtUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 认证接口
 * POST /api/auth/register  注册
 * POST /api/auth/login     登录
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;

    /**
     * 用户注册
     */
    @PostMapping("/register")
    public ApiResponse<?> register(@Valid @RequestBody RegisterRequest request) {
        try {
            User user = userService.register(request);
            log.info("用户注册成功: {}", user.getUsername());

            Map<String, Object> data = new HashMap<>();
            data.put("userId", user.getId());
            data.put("username", user.getUsername());
            return ApiResponse.success("注册成功", data);
        } catch (RuntimeException e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    /**
     * 用户登录
     */
    @PostMapping("/login")
    public ApiResponse<?> login(@Valid @RequestBody LoginRequest request) {
        try {
            // Spring Security验证用户名密码
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getUsername(), request.getPassword())
            );

            // 生成JWT令牌
            String token = jwtUtil.generateToken(request.getUsername());
            User user = userService.findByUsername(request.getUsername());

            log.info("用户登录成功: {}", request.getUsername());

            Map<String, Object> data = new HashMap<>();
            data.put("token", token);
            data.put("userId", user.getId());
            data.put("username", user.getUsername());
            data.put("role", user.getRole());
            data.put("email", user.getEmail());
            return ApiResponse.success("登录成功", data);

        } catch (AuthenticationException e) {
            log.warn("登录失败: {}", request.getUsername());
            return ApiResponse.error(401, "用户名或密码错误");
        }
    }
}
