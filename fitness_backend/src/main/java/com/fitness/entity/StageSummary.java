package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import java.time.LocalDate;

/**
 * 阶段总结表（对应数据库表 t_stage_summary）
 */
@Data
@TableName("t_stage_summary")
public class StageSummary {
    /** 总结ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 患者ID */
    private Long patientId;

    /** 周期开始 */
    private LocalDate periodStart;

    /** 周期结束 */
    private LocalDate periodEnd;

    /** 周期天数（7/14/30） */
    private Integer periodDays;

    /** 总结内容 */
    private String content;

    /** 数据依据 */
    private String dataBasis;

    /** 最高风险等级（none/low/medium/high，来源于本周期风险预警） */
    private String riskLevel;

    /** 结构化指标 JSON（全部来自数据库统计） */
    private String metricsJson;

    /** 本周期有效康复记录数（运动 + 不适，排除软删除） */
    private Integer recordCount;

    /** 生成方式：rule（规则统计，未使用大模型）/ legacy（旧版总结） */
    private String generatedType;

    /** 生成时间 */
    private LocalDateTime createdAt;

    /** 最近一次重新生成/更新时间 */
    private LocalDateTime updatedAt;

    /** 状态：active（有效）/ expired（同周期有效记录不足 3 条时标记过期，不再展示） */
    private String status;

    /** 标记过期时间；重新生成有效总结时清空（显式更新 null 以覆盖数据库旧值） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime expiredAt;

}