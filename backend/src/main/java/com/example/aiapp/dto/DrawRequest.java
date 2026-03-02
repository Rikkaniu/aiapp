package com.example.aiapp.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * AI绘画请求DTO
 */
@Data
public class DrawRequest {
    @NotBlank(message = "提示词不能为空")
    private String prompt;

    private Integer width = 512;
    private Integer height = 512;
    private String style = "realistic";  // realistic / anime / artistic
}
