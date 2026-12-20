package com.fitness.modules.patient.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 不适记录请求：新表单传字典编码；“其他”部位由 bodyPartOther 补充说明。
 * 兼容旧接口传入的 bodyPart 中文文本（服务层兜底推断身体部位编码）。
 */
@Data
public class DiscomfortRequest {
    /** 不适部位中文显示（旧接口兼容/回退） */
    @Size(max = 50, message = "不适部位不能超过50字")
    private String bodyPart;

    /** 不适部位字典编码（复用 injury_part：knee/ankle/shoulder/lumbar/cervical/elbow/hip/other） */
    @Size(max = 50, message = "不适部位编码过长")
    private String bodyPartCode;

    /** 选择“其他部位”时填写的具体不适部位 */
    @Size(max = 50, message = "其他部位名称不能超过50字")
    private String bodyPartOther;

    /** 症状类型编码（symptom_type） */
    @Size(max = 30, message = "症状类型编码过长")
    private String symptomType;

    /** yyyy-MM-dd HH:mm:ss 或 yyyy-MM-ddTHH:mm:ss */
    @NotBlank(message = "请选择不适发生时间")
    private String occurTime;

    /** 严重程度编码（severity：mild/moderate/severe），兼容旧中文值在服务层统一映射 */
    @Size(max = 20, message = "程度编码过长")
    private String severity;

    /** 疼痛评分 0-10 */
    @NotNull(message = "请选择疼痛评分")
    @Min(value = 0, message = "疼痛评分需在0-10之间")
    @Max(value = 10, message = "疼痛评分需在0-10之间")
    private Integer painScore;

    /** 持续时间（分钟），选填 */
    @Min(value = 0, message = "持续时间不能为负数")
    @Max(value = 1440, message = "持续时间不能超过1440分钟")
    private Integer durationMinutes;

    /** 触发场景编码（trigger_scene） */
    @Size(max = 30, message = "触发场景编码过长")
    private String triggerScene;

    @Size(max = 1000, message = "症状描述不能超过1000字")
    private String description;

    @Size(max = 500, message = "备注不能超过500字")
    private String remark;
}
