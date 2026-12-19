package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 授权记录表（对应数据库表 t_authorization）
 */
@Data
@TableName("t_authorization")
public class Authorization {
    /** 授权ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 申请ID */
    private Long requestId;

    /** 授权类型 */
    private String authType;

    /** 创建时间 */
    private LocalDateTime createdAt;

}