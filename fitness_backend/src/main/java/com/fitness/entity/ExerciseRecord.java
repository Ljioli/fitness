package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import java.time.LocalDate;

/**
 * 运动记录表（对应数据库表 t_exercise_record）
 */
@Data
@TableName("t_exercise_record")
public class ExerciseRecord {
    /** 记录ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 患者ID */
    private Long patientId;

    /** 运动项目 */
    private String exerciseType;

    /** 运动日期 */
    private LocalDate exerciseDate;

    /** 时长分钟 */
    private Integer duration;

    /** 强度 */
    private String intensity;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createdAt;

}