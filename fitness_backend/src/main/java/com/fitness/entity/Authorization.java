package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 授权记录表（对应数据库表 t_authorization）。
 * 模块6：授权记录采用撤销标记审计，撤销时写入 revoked_at，不再物理删除；
 * 重新授权时清空 revoked_at 复用原记录。
 */
@Data
@TableName("t_authorization")
public class Authorization {
    /** 授权ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 申请ID */
    private Long requestId;

    /** 授权类型：basic/exercise/discomfort/ai_summary */
    private String authType;

    /** 撤销时间；为空表示当前有效 */
    private LocalDateTime revokedAt;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
