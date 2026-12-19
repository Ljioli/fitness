package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * AI调用日志表（对应数据库表 t_ai_call_log）
 */
@Data
@TableName("t_ai_call_log")
public class AiCallLog {
    /** 日志ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 调用用户ID */
    private Long userId;

    /** 调用类型 */
    private String callType;

    /** 调用状态 */
    private String status;

    /** 错误信息 */
    private String errorMsg;

    /** 耗时ms */
    private Integer costMs;

    /** 调用时间 */
    private LocalDateTime createdAt;

}