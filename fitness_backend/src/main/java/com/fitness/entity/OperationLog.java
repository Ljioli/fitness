package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 操作日志表（对应数据库表 t_operation_log）
 */
@Data
@TableName("t_operation_log")
public class OperationLog {
    /** 日志ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 操作人用户ID */
    private Long operatorId;

    /** 操作类型 */
    private String operation;

    /** 操作详情 */
    private String detail;

    /** 操作时间 */
    private LocalDateTime createdAt;

}