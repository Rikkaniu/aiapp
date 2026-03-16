package com.example.aiapp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;

/**
 * 统一 API 响应格式
 *
 * <p>HTTP 状态码始终为 200；业务状态通过 code 字段区分：
 * <ul>
 *   <li>200 - 成功</li>
 *   <li>400 - 参数/业务错误</li>
 *   <li>401 - 未认证</li>
 *   <li>403 - 无权限</li>
 *   <li>404 - 资源不存在</li>
 *   <li>500 - 服务器错误</li>
 * </ul>
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private final int    code;
    private final String message;
    private final T      data;

    private ApiResponse(int code, String message, T data) {
        this.code    = code;
        this.message = message;
        this.data    = data;
    }

    // ===== 成功响应 =====

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(200, "success", data);
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(200, message, data);
    }

    public static ApiResponse<Void> ok(String message) {
        return new ApiResponse<>(200, message, null);
    }

    // ===== 失败响应 =====

    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(500, message, null);
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }

    public static <T> ApiResponse<T> notFound(String resource) {
        return new ApiResponse<>(404, resource + "不存在", null);
    }

    public static <T> ApiResponse<T> forbidden() {
        return new ApiResponse<>(403, "无权访问", null);
    }

    // ===== 辅助 =====

    public boolean isSuccess() {
        return this.code == 200;
    }
}
