package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 康复师档案表（对应数据库表 t_therapist）
 */
@Data
@TableName("t_therapist")
public class Therapist {
    /** 档案ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 专业方向 */
    private String specialty;

    /** 职称 */
    private String title;

    /** 所在机构 */
    private String institution;

    /** 从业年限 */
    private Integer yearsOfExperience;

    /** 个人简介 */
    private String introduction;

    /** 资质证明URL */
    private String certificateUrl;

    /** 审核状态 pending/approved/rejected */
    private String auditStatus;

    /** 审核意见 */
    private String auditRemark;

    /** 审核人用户ID */
    private Long auditorId;

    /** 审核时间 */
    private LocalDateTime auditedAt;

    /** 来源 self_register/admin_created */
    private String source;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

}