package com.fitness.modules.therapist.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RejectRequest {
    @Size(max = 500, message = "拒绝原因不能超过500字")
    private String reason;
}
