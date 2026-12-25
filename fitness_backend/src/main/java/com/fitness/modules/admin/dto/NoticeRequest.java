package com.fitness.modules.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员新增/编辑系统公告
 */
@Data
public class NoticeRequest {
    @NotBlank(message = "公告标题不能为空")
    @Size(max = 200, message = "公告标题不能超过200字")
    private String title;

    @NotBlank(message = "公告正文不能为空")
    @Size(max = 4000, message = "公告正文不能超过4000字")
    private String content;

    /** 是否发布：0 草稿 1 发布；新增不填默认草稿 */
    private Integer enabled;
}
