package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 知识片段表（对应数据库表 t_knowledge_chunk）
 */
@Data
@TableName("t_knowledge_chunk")
public class KnowledgeChunk {
    /** 片段ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 文档ID */
    private Long docId;

    /** 片段序号 */
    private Integer chunkIndex;

    /** 片段正文 */
    private String content;

    /** 向量ID */
    private String vectorId;

    /** 创建时间 */
    private LocalDateTime createdAt;

}