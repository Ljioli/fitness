package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 知识文档表（对应数据库表 t_knowledge_doc）
 * 模块7：补充正文、适用部位、损伤类型、康复阶段、标签、来源、禁忌与失败原因。
 */
@Data
@TableName("t_knowledge_doc")
public class KnowledgeDoc {
    /** 文档ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 文档标题 */
    private String title;

    /** 知识分类 */
    private String category;

    /** 适用部位字典编码（injury_part） */
    private String bodyPart;

    /** 损伤类型 */
    private String injuryType;

    /** 康复阶段字典编码（rehab_stage） */
    private String rehabStage;

    /** 标签，英文逗号分隔 */
    private String tags;

    /** 文档描述 / 适用情况摘要 */
    private String description;

    /** 知识正文 */
    private String content;

    /** 来源 */
    private String source;

    /** 禁忌与注意事项 */
    private String contraindications;

    /** 文件URL */
    private String fileUrl;

    /** 处理状态：pending/processing/success/failed */
    private String processStatus;

    /** 处理失败原因（仅管理员可见） */
    private String failureReason;

    /** 是否启用：0停用 1启用 */
    private Integer enabled;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

}
