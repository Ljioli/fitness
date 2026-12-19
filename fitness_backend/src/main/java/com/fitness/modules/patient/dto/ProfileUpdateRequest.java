package com.fitness.modules.patient.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProfileUpdateRequest {
    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名过长")
    private String realName;

    @Size(max = 20, message = "手机号过长")
    private String phone;

    @Size(max = 10, message = "性别过长")
    private String gender;

    /** yyyy-MM-dd，可为空 */
    private String birthDate;

    private BigDecimal height;
    private BigDecimal weight;

    @Size(max = 500, message = "既往病史过长")
    private String medicalHistory;
}
