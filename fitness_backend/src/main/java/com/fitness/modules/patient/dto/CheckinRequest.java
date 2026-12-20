package com.fitness.modules.patient.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 今日康复打卡请求：一次提交可选择运动、可选不适，两者至少填写一项。
 */
@Data
public class CheckinRequest {
    /** 今天是否完成运动：true=有运动；false=没有运动（快速跳过运动部分） */
    @NotNull(message = "请选择今天是否完成运动")
    private Boolean exerciseDone;

    /** 是否出现不适：true=有不适；false=没有不适（快速跳过不适部分） */
    @NotNull(message = "请选择是否出现不适")
    private Boolean hasDiscomfort;

    /** 运动记录内容，exerciseDone=true 时必填 */
    @Valid
    private ExerciseRequest exercise;

    /** 不适记录内容，hasDiscomfort=true 时必填 */
    @Valid
    private DiscomfortRequest discomfort;
}
