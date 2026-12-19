package com.fitness.entity;

import lombok.Data;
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

    /** 总结内容 */
    private String content;

    /** 数据依据 */
    private String dataBasis;

    /** 生成时间 */
    private LocalDateTime createdAt;

}