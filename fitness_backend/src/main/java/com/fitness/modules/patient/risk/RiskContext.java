package com.fitness.modules.patient.risk;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 风险评估输入上下文（纯数据对象，供规则引擎单元测试直接构造）。
 */
@Data
public class RiskContext {

    /** 本次提交/编辑关联的运动记录，可为空 */
    private ExerciseData exercise;

    /** 本次提交/编辑的不适记录，可为空；历史连续/同部位对比规则需要当前不适记录 */
    private DiscomfortData discomfort;

    /** 该患者其他未删除的不适记录（不含当前不适记录自身），用于趋势类规则 */
    private List<DiscomfortData> history = new ArrayList<>();

    @Data
    public static class ExerciseData {
        private Long id;
        private LocalDate exerciseDate;
        private String exerciseType;
        private Integer duration;
        private String intensity;
        private Integer painBefore;
        private Integer painAfter;
        private String completionStatus;
        private String stopReason;
    }

    @Data
    public static class DiscomfortData {
        private Long id;
        private String bodyPartCode;
        private String bodyPartText;
        private String symptomType;
        private String symptomTypeText;
        private String severity;
        private Integer painScore;
        private LocalDateTime occurTime;
        private String description;
    }
}
