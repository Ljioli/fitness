package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 求助申请表（对应数据库表 t_help_request）。
 * 模块6：状态机收敛为 pending / serving / completed / rejected / withdrawn。
 */
@Data
@TableName("t_help_request")
public class HelpRequest {
    /** 申请ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 患者ID */
    private Long patientId;

    /** 康复师ID */
    private Long therapistId;

    /** 求助描述 */
    private String description;

    /** 问题类型：training_question/discomfort_worsening/plan_adjustment/followup_consultation/other */
    private String requestType;

    /** 紧急程度：normal/urgent/emergency */
    private String urgency;

    /** 关联风险预警ID（可选） */
    private Long riskAlertId;

    /** 关联阶段总结ID（可选） */
    private Long summaryId;

    /** 状态：pending/serving/completed/rejected/withdrawn */
    private String status;

    /** 拒绝原因 */
    private String rejectReason;

    /** 提交时间（服务数据窗口起始基准） */
    private LocalDateTime createdAt;

    /** 受理时间 */
    private LocalDateTime acceptedAt;

    /** 完成时间 */
    private LocalDateTime completedAt;

    /** 撤回时间 */
    private LocalDateTime withdrawnAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
