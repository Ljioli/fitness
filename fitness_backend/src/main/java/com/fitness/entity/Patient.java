package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.math.BigDecimal;

/**
 * 患者档案表（对应数据库表 t_patient）
 */
@Data
@TableName("t_patient")
public class Patient {
    /** 档案ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 性别 */
    private String gender;

    /** 出生日期 */
    private LocalDate birthDate;

    /** 身高cm */
    private BigDecimal height;

    /** 体重kg */
    private BigDecimal weight;

    /** 既往病史 */
    private String medicalHistory;

    /** 受伤部位字典编码 */
    private String injuryPart;

    /** 损伤/诊断名称 */
    private String injuryType;

    /** 受伤日期 */
    private LocalDate injuryDate;

    /** 手术日期 */
    private LocalDate surgeryDate;

    /** 康复阶段字典编码 */
    private String rehabStage;

    /** 康复目标 */
    private String rehabGoal;

    /** 禁忌事项 */
    private String contraindications;

    /** 当前主要症状 */
    private String currentSymptoms;

    /** 过敏史 */
    private String allergyHistory;

    /** 档案是否完善：0否 1是 */
    private Integer profileCompleted;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

}