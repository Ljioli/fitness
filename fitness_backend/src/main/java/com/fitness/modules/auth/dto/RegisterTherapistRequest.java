package com.fitness.modules.auth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class RegisterTherapistRequest {
    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 30, message = "用户名长度需为3-30位")
    @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "用户名仅支持字母、数字和下划线")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 50, message = "密码长度需为6-50位")
    private String password;

    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名过长")
    private String realName;

    @NotBlank(message = "手机号不能为空")
    @Size(max = 20, message = "手机号过长")
    private String phone;

    @NotBlank(message = "专业方向不能为空")
    @Size(max = 100, message = "专业方向过长")
    private String specialty;

    @NotBlank(message = "职称不能为空")
    @Size(max = 50, message = "职称过长")
    private String title;

    @NotBlank(message = "所在机构不能为空")
    @Size(max = 100, message = "所在机构过长")
    private String institution;

    @NotNull(message = "从业年限不能为空")
    @Min(value = 0, message = "从业年限不能小于0")
    @Max(value = 80, message = "从业年限不能超过80")
    private Integer yearsOfExperience;

    @NotBlank(message = "个人简介不能为空")
    @Size(max = 1000, message = "个人简介过长")
    private String introduction;

    @NotEmpty(message = "请上传1至5份证件材料")
    @Size(min = 1, max = 5, message = "证件材料需为1至5份")
    @Valid
    private List<CredentialMetaRequest> credentials;
}
