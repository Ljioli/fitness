package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 运动记录表（对应数据库表 t_exercise_record）
 * 兼容旧字段 exercise_type / intensity / remark，新增编码、组次、疼痛、疲劳、完成情况与软删除字段。
 */
@Data
@TableName("t_exercise_record")
public class ExerciseRecord {
    /** 记录ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 患者ID */
    private Long patientId;

    /** 运动项目字典编码（exercise_item） */
    private String exerciseCode;

    /** 运动项目中文显示名（旧字段保留；选择“其他”时为补充说明） */
    private String exerciseType;

    /** 运动日期 */
    private LocalDate exerciseDate;

    /** 时长分钟 */
    private Integer duration;

    /** 组数 */
    private Integer sets;

    /** 每组次数 */
    private Integer reps;

    /** 强度编码（intensity：low/medium/high） */
    private String intensity;

    /** 主观疲劳度 1-10 */
    private Integer rpe;

    /** 训练前疼痛评分 0-10 */
    private Integer painBefore;

    /** 训练后疼痛评分 0-10 */
    private Integer painAfter;

    /** 完成情况编码（completion_status：completed/partial/stopped） */
    private String completionStatus;

    /** 未完成或停止原因 */
    private String stopReason;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    /** 软删除标记：0未删除 1已删除 */
    @TableLogic
    private Integer deleted;

}
