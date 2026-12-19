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

    /** basic / exercise / discomfort */
    private List<String> authTypes;
}
