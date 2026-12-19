package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 指导建议表（对应数据库表 t_guidance）
 */
@Data
@TableName("t_guidance")
public class Guidance {
    /** 建议ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 申请ID */
    private Long requestId;

    /** 康复师ID */
    private Long therapistId;

    /** 建议内容 */
    private String content;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

}