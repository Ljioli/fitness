package com.fitness.modules.therapist.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class GuidanceRequest {
    @NotBlank(message = "指导建议内容不能为空")
    @Size(max = 2000, message = "指导建议不能超过2000字")
    private String content;
}
