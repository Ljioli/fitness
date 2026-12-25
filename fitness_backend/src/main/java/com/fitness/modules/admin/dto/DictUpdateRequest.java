package com.fitness.modules.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员编辑字典项：字典类型与编码创建后不可修改，避免历史数据失去对应关系
 */
@Data
public class DictUpdateRequest {
    @NotBlank(message = "字典名称不能为空")
    @Size(max = 100, message = "字典名称不能超过100个字符")
    private String dictName;

    private Integer sort;

    private Integer enabled;
}
