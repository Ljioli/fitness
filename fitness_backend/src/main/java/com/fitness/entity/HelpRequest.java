package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 求助申请表（对应数据库表 t_help_request）
 */
@Data
@TableName("t_help_request")
public class HelpRequest {
    /** 申请ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 患者ID */
    private Long patientId;

    /** 康复师ID */
    private Long therapistId;

    /** 求助描述 */
    private String description;

    /** 状态 pending/accepted/serving/completed/rejected */
    private String status;

    /** 拒绝原因 */
    private String rejectReason;

    /** 提交时间 */
    private LocalDateTime createdAt;

    /** 受理时间 */
    private LocalDateTime acceptedAt;

    /** 完成时间 */
    private LocalDateTime completedAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

}