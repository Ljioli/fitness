package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 知识文档表（对应数据库表 t_knowledge_doc）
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

    /** 文件URL */
    private String fileUrl;

    /** 文档描述 */
    private String description;

    /** 处理状态 */
    private String processStatus;

    /** 是否启用 */
    private Integer enabled;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

}