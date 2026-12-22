package com.fitness.modules.patient.dto;

import lombok.Data;

/**
 * 生成阶段总结请求：periodDays 仅支持 7 / 14 / 30，未传默认近14天。
 */
@Data
public class GenerateSummaryRequest {
    private Integer periodDays;
}
