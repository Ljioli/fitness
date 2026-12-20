package com.fitness.modules.patient.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 患者当前康复档案保存请求。
 * 核心必填项（受伤部位、损伤类型、康复阶段）与日期逻辑在服务层校验，
 * 以便返回统一的业务错误文案。
 */
@Data
public class RehabProfileRequest {

    /** 受伤部位字典编码，必填 */
    @Size(max = 50, message = "受伤部位编码过长")
    private String injuryPart;

    /** 损伤/诊断名称，必填 */
    @Size(max = 100, message = "损伤类型不能超过100字")
    private String injuryType;

    /** 受伤日期，yyyy-MM-dd，选填 */
    private String injuryDate;

    /** 手术日期，yyyy-MM-dd，选填 */
    private String surgeryDate;

    /** 康复阶段字典编码，必填 */
    @Size(max = 30, message = "康复阶段编码过长")
    private String rehabStage;

    /** 康复目标，选填 */
    @Size(max = 500, message = "康复目标不能超过500字")
    private String rehabGoal;

    /** 禁忌事项，选填 */
    @Size(max = 500, message = "禁忌事项不能超过500字")
    private String contraindications;

    /** 当前主要症状，选填 */
    @Size(max = 500, message = "当前主要症状不能超过500字")
    private String currentSymptoms;

    /** 过敏史，选填 */
    @Size(max = 255, message = "过敏史不能超过255字")
    private String allergyHistory;
}
