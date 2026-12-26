package com.fitness.modules.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员在康复师详情抽屉中编辑证件文字信息（不替换文件）
 */
@Data
public class TherapistCredentialUpdateRequest {
    @NotNull(message = "证件ID不能为空")
    private Long id;

    @NotBlank(message = "证件类型不能为空")
    @Size(max = 50, message = "证件类型过长")
    private String credentialType;

    @NotBlank(message = "证件编号不能为空")
    @Size(max = 100, message = "证件编号过长")
    private String credentialNo;

    @NotBlank(message = "发证机构不能为空")
    @Size(max = 100, message = "发证机构过长")
    private String issuer;

    /** 有效期（选填），格式 yyyy-MM-dd */
    @Size(max = 20, message = "有效期格式不正确")
    private String validUntil;
}
