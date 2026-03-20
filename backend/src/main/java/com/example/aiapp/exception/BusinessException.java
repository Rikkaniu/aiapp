package com.example.aiapp.exception;

import lombok.Getter;

/**
 * 业务逻辑异常
 * 用于替代在 Service 层直接 throw new RuntimeException("消息")
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(String message) {
        super(message);
        this.code = 400;
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    // 快捷工厂方法
    public static BusinessException notFound(String resource) {
        return new BusinessException(404, resource + "不存在");
    }

    public static BusinessException forbidden() {
        return new BusinessException(403, "无权访问该资源");
    }

    public static BusinessException badRequest(String msg) {
        return new BusinessException(400, msg);
    }
}
