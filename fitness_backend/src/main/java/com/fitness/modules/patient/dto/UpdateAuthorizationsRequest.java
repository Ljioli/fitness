package com.fitness.modules.patient.dto;

import lombok.Data;

import java.util.List;

/**
 * 模块6：患者调整可选授权范围（exercise/discomfort/ai_summary）。
 * basic 默认授权且不可撤销，传入也会被忽略。
 */
@Data
public class UpdateAuthorizationsRequest {
    private List<String> authTypes;
}
