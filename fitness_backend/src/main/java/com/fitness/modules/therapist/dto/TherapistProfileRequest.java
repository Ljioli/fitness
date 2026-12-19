package com.fitness.modules.therapist.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TherapistProfileRequest {
    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名过长")
    private String realName;

    @Size(max = 20, message = "手机号过长")
    private String phone;

    @NotBlank(message = "专业方向不能为空")
    @Size(max = 100, message = "专业方向过长")
    private String specialty;

    @Size(max = 50, message = "职称过长")
    private String title;

    @Size(max = 1000, message = "个人简介过长")
    private String introduction;
}
