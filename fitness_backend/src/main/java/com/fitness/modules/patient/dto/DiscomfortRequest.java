package com.fitness.modules.patient.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DiscomfortRequest {
    @NotBlank(message = "请选择不适部位")
    @Size(max = 50, message = "部位过长")
    private String bodyPart;

    @Size(max = 1000, message = "描述过长")
    private String description;

    /** yyyy-MM-dd HH:mm:ss 或 yyyy-MM-ddTHH:mm:ss */
    @NotBlank(message = "请选择发生时间")
    private String occurTime;

    @Size(max = 20, message = "程度过长")
    private String severity;

    @Size(max = 500, message = "备注过长")
    private String remark;
}
