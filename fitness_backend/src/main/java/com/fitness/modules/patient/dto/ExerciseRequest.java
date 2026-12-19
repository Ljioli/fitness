package com.fitness.modules.patient.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ExerciseRequest {
    @NotBlank(message = "请选择运动项目")
    @Size(max = 50, message = "运动项目过长")
    private String exerciseType;

    /** yyyy-MM-dd */
    @NotBlank(message = "请选择运动日期")
    private String exerciseDate;

    @NotNull(message = "请填写持续时间")
    @Min(value = 1, message = "持续时间至少1分钟")
    @Max(value = 600, message = "持续时间不能超过600分钟")
    private Integer duration;

    @Size(max = 20, message = "强度过长")
    private String intensity;

    @Size(max = 500, message = "备注过长")
    private String remark;
}
