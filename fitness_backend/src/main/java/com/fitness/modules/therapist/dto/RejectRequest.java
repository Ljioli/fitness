package com.fitness.modules.therapist.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RejectRequest {
    @NotBlank(message = "请填写拒绝原因")
    @Size(max = 500, message = "拒绝原因不能超过500字")
    private String reason;
}
