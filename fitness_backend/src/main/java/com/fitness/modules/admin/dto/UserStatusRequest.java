package com.fitness.modules.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UserStatusRequest {
    /** 0 禁用 / 1 启用 */
    @NotNull(message = "启用状态不能为空")
    private Integer enabled;
}
