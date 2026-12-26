package com.fitness.modules.admin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 管理员编辑康复师资料（不含密码，密码重置仍走原接口）
 */
@Data
public class UpdateTherapistRequest {
    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名过长")
    private String realName;

    @NotBlank(message = "手机号不能为空")
    @Size(max = 20, message = "手机号过长")
    private String phone;

    @NotBlank(message = "所在机构不能为空")
    @Size(max = 100, message = "所在机构过长")
    private String institution;

    @NotBlank(message = "职称不能为空")
    @Size(max = 50, message = "职称过长")
    private String title;

    @NotBlank(message = "专业方向不能为空")
    @Size(max = 100, message = "专业方向过长")
    private String specialty;

    @NotNull(message = "从业年限不能为空")
    @Min(value = 0, message = "从业年限不能小于0")
    @Max(value = 80, message = "从业年限不能超过80")
    private Integer yearsOfExperience;

    @NotBlank(message = "个人简介不能为空")
    @Size(max = 1000, message = "个人简介过长")
    private String introduction;

    @Valid
    private List<TherapistCredentialUpdateRequest> credentials;
}
