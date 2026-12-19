package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 症状提取表（对应数据库表 t_symptom）
 */
@Data
@TableName("t_symptom")
public class Symptom {
    /** 提取ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 患者ID */
    private Long patientId;

    /** 会话ID */
    private Long sessionId;

    /** 症状部位 */
    private String bodyPart;

    /** 症状描述 */
    private String symptomDesc;

    /** 持续时间描述 */
    private String durationDesc;

    /** 是否确认 */
    private Integer confirmed;

    /** 创建时间 */
    private LocalDateTime createdAt;

}