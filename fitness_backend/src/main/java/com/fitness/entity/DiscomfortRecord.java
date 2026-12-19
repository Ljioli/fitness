package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 不适记录表（对应数据库表 t_discomfort_record）
 */
@Data
@TableName("t_discomfort_record")
public class DiscomfortRecord {
    /** 记录ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 患者ID */
    private Long patientId;

    /** 不适部位 */
    private String bodyPart;

    /** 具体描述 */
    private String description;

    /** 发生时间 */
    private LocalDateTime occurTime;

    /** 程度 */
    private String severity;

    /** 来源 manual/ai_confirmed */
    private String source;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createdAt;

}