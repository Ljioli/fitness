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

    /** 问题类型：training_question/discomfort_worsening/plan_adjustment/followup_consultation/other（缺省 other） */
    private String requestType;

    /** 紧急程度：normal/urgent/emergency（缺省 normal） */
    private String urgency;

    /** basic / exercise / discomfort / ai_summary（阶段总结） */
    private List<String> authTypes;

    /** 模块4：一键求助关联的风险预警ID（普通求助不传） */
    private Long alertId;

    /** 模块6：关联风险预警ID（与 alertId 等价，优先取 alertId） */
    private Long riskAlertId;

    /** 模块6：关联阶段总结ID（可选，需同时授权 ai_summary） */
    private Long summaryId;

    /** 模块4：一键求助时患者是否已确认授权范围（alertId 非空时必填 true） */
    private Boolean riskAuthConfirmed;
}
