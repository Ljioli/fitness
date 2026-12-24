package com.fitness.modules.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员新增/编辑知识文档请求（模块7）。
 * 处理状态与正文的联动规则由 Service 统一校验：
 * - processStatus 仅支持 pending/processing/success/failed；
 * - success 必须填写正文；
 * - 仅 success 且正文非空时才允许启用。
 */
@Data
public class KnowledgeRequest {
    @NotBlank(message = "文档标题不能为空")
    @Size(max = 200, message = "标题不能超过200字")
    private String title;

    @NotBlank(message = "请选择知识分类")
    @Size(max = 50, message = "分类过长")
    private String category;

    /** 适用部位字典编码（injury_part），可为空 */
    @Size(max = 50, message = "适用部位编码过长")
    private String bodyPart;

    /** 损伤类型（自由文本），可为空 */
    @Size(max = 100, message = "损伤类型不能超过100字")
    private String injuryType;

    /** 康复阶段字典编码（rehab_stage），可为空 */
    @Size(max = 30, message = "康复阶段编码过长")
    private String rehabStage;

    /** 标签，多个标签用中英文逗号分隔 */
    @Size(max = 500, message = "标签不能超过500字")
    private String tags;

    @Size(max = 500, message = "文档描述不能超过500字")
    private String description;

    /** 知识正文 */
    @Size(max = 100000, message = "正文不能超过100000字")
    private String content;

    @Size(max = 200, message = "来源不能超过200字")
    private String source;

    @Size(max = 1000, message = "禁忌与注意事项不能超过1000字")
    private String contraindications;

    @Size(max = 255, message = "文件地址过长")
    private String fileUrl;

    /** 处理状态：pending/processing/success/failed；新增不传默认 pending */
    @Size(max = 20, message = "处理状态取值过长")
    private String processStatus;

    /** 处理失败原因（仅管理员可见） */
    @Size(max = 500, message = "失败原因不能超过500字")
    private String failureReason;

    /** 1 启用 / 0 停用；新增不传默认 0（停用） */
    private Integer enabled;
}
