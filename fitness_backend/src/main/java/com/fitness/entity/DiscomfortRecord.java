package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 不适记录表（对应数据库表 t_discomfort_record）
 * 兼容旧字段 body_part / severity / remark，新增关联运动、统一编码、疼痛评分、持续时间、触发场景与软删除字段。
 */
@Data
@TableName("t_discomfort_record")
public class DiscomfortRecord {
    /** 记录ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 患者ID */
    private Long patientId;

    /** 关联运动记录ID，可空；为空表示非运动场景的独立不适 */
    private Long exerciseRecordId;

    /** 不适部位中文显示名（旧字段保留；选择“其他”时为补充说明） */
    private String bodyPart;

    /** 不适部位字典编码（复用 injury_part 统一身体部位编码） */
    private String bodyPartCode;

    /** 症状类型编码（symptom_type） */
    private String symptomType;

    /** 疼痛评分 0-10 */
    private Integer painScore;

    /** 持续时间（分钟） */
    private Integer durationMinutes;

    /** 触发场景编码（trigger_scene） */
    private String triggerScene;

    /** 具体描述 */
    private String description;

    /** 发生时间 */
    private LocalDateTime occurTime;

    /** 程度编码（severity：mild/moderate/severe） */
    private String severity;

    /** 来源 manual/ai_confirmed */
    private String source;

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
