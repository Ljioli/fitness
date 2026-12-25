package com.fitness.modules.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员新增字典项
 */
@Data
public class DictRequest {
    @NotBlank(message = "字典类型不能为空")
    @Size(max = 50, message = "字典类型不能超过50个字符")
    private String dictType;

    @NotBlank(message = "字典编码不能为空")
    @Size(max = 50, message = "字典编码不能超过50个字符")
    private String dictCode;

    @NotBlank(message = "字典名称不能为空")
    @Size(max = 100, message = "字典名称不能超过100个字符")
    private String dictName;

    private Integer sort;

    private Integer enabled;
}
