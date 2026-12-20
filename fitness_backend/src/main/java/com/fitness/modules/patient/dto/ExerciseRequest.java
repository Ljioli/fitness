package com.fitness.modules.patient.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 运动记录请求：编码类字段在服务层按字典校验，既支持新打卡流程，也兼容旧接口传入的中文项目/强度。
 */
@Data
public class ExerciseRequest {
    /** 运动项目字典编码（exercise_item），新表单必填 */
    @Size(max = 50, message = "运动项目编码过长")
    private String exerciseCode;

    /** 运动项目中文名称（兼容旧接口；选择“其他”时可作为补充说明回退） */
    @Size(max = 50, message = "运动项目不能超过50字")
    private String exerciseType;

    /** 选择“其他运动”时填写的具体运动名称 */
    @Size(max = 50, message = "其他运动名称不能超过50字")
    private String exerciseOther;

    /** yyyy-MM-dd */
    @NotBlank(message = "请选择运动日期")
    private String exerciseDate;

    @NotNull(message = "请填写运动时长")
    @Min(value = 1, message = "运动时长至少1分钟")
    @Max(value = 600, message = "运动时长不能超过600分钟")
    private Integer duration;

    @Min(value = 1, message = "组数至少为1")
    @Max(value = 999, message = "组数不能超过999")
    private Integer sets;

    @Min(value = 1, message = "每组次数至少为1")
    @Max(value = 9999, message = "每组次数不能超过9999")
    private Integer reps;

    /** 强度编码（intensity：low/medium/high），兼容旧中文值在服务层统一映射 */
    @Size(max = 20, message = "运动强度编码过长")
    private String intensity;

    /** 主观疲劳度 1-10，选填 */
    @Min(value = 1, message = "主观疲劳度需在1-10之间")
    @Max(value = 10, message = "主观疲劳度需在1-10之间")
    private Integer rpe;

    /** 训练前疼痛评分 0-10，选填 */
    @Min(value = 0, message = "训练前疼痛评分需在0-10之间")
    @Max(value = 10, message = "训练前疼痛评分需在0-10之间")
    private Integer painBefore;

    /** 训练后疼痛评分 0-10，选填 */
    @Min(value = 0, message = "训练后疼痛评分需在0-10之间")
    @Max(value = 10, message = "训练后疼痛评分需在0-10之间")
    private Integer painAfter;

    /** 完成情况编码（completion_status：completed/partial/stopped） */
    @Size(max = 20, message = "完成情况编码过长")
    private String completionStatus;

    /** 未完成或中途停止原因，选填；非 completed 时必填 */
    @Size(max = 500, message = "停止原因不能超过500字")
    private String stopReason;

    @Size(max = 500, message = "备注不能超过500字")
    private String remark;
}
