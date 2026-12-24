package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 指导建议表（对应数据库表 t_guidance）。
 * 模块6：同一申请每次保存生成新版本（version_no 递增），历史版本保留，不做无痕覆盖。
 */
@Data
@TableName("t_guidance")
public class Guidance {
    /** 建议ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 申请ID */
    private Long requestId;

    /** 康复师ID */
    private Long therapistId;

    /** 版本号：同一申请从 1 递增 */
    private Integer versionNo;

    /** 建议内容 */
    private String content;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
