package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 风险预警表（对应数据库表 t_risk_alert）
 * 模块4：每次提交/编辑康复记录时由确定性规则生成或更新一条预警；
 * 同一来源记录（source_type + source_id）唯一，避免重复生成。
 */
@Data
@TableName("t_risk_alert")
public class RiskAlert {
    /** 预警ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 患者ID */
    private Long patientId;

    /** 来源记录类型：exercise / discomfort */
    private String sourceType;

    /** 来源记录ID */
    private Long sourceId;

    /** 风险等级：low / medium / high */
    private String riskLevel;

    /** 命中规则编码（主规则） */
    private String ruleCode;

    /** 规则原因说明（不含医学诊断结论） */
    private String message;

    /** 下一步建议 */
    private String suggestion;

    /** 状态：pending / help_requested / handled / no_action / closed */
    private String status;

    /** 处理人用户ID */
    private Long handledBy;

    /** 处理时间 */
    private LocalDateTime handledAt;

    /** 一键求助关联的求助申请ID */
    private Long helpRequestId;

    /** 康复师处理备注 */
    private String handleNote;

    /** 来源记录摘要（用于风险历史和求助描述自动带入） */
    private String sourceSummary;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
