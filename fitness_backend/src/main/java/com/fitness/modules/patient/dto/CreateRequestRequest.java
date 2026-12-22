package com.fitness.modules.patient.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class CreateRequestRequest {
    @NotNull(message = "请选择康复师")
    private Long therapistId;

    @NotBlank(message = "请填写康复诉求")
    @Size(max = 1000, message = "求助描述不能超过1000字")
    private String description;

    /** basic / exercise / discomfort / ai_summary（阶段总结） */
    private List<String> authTypes;

    /** 模块4：一键求助关联的风险预警ID（普通求助不传） */
    private Long alertId;

    /** 模块4：一键求助时患者是否已确认授权范围（alertId 非空时必填 true） */
    private Boolean riskAuthConfirmed;
}
