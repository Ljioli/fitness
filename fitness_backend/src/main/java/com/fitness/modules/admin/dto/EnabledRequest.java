package com.fitness.modules.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 通用启停/发布状态请求（字典项、公告）
 */
@Data
public class EnabledRequest {
    @NotNull(message = "状态不能为空")
    private Integer enabled;
}
