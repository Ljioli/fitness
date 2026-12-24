package com.fitness.modules.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 管理员启用/停用知识文档请求（模块7）。
 */
@Data
public class KnowledgeEnabledRequest {
    /** 0 停用 / 1 启用 */
    @NotNull(message = "启用状态不能为空")
    private Integer enabled;
}
