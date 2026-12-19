package com.fitness.modules.admin.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResetPasswordRequest {
    /** 新密码，不填则重置为 123456 */
    @Size(min = 6, max = 50, message = "密码长度需为6-50位")
    private String newPassword;
}
