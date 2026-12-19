package com.fitness.modules.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class KnowledgeRequest {
    @NotBlank(message = "文档标题不能为空")
    @Size(max = 200, message = "标题不能超过200字")
    private String title;

    @NotBlank(message = "请选择知识分类")
    @Size(max = 50, message = "分类过长")
    private String category;

    @Size(max = 500, message = "文档描述不能超过500字")
    private String description;

    @Size(max = 255, message = "文件地址过长")
    private String fileUrl;

    /** 1 启用 / 0 停用，默认 1 */
    private Integer enabled;
}
