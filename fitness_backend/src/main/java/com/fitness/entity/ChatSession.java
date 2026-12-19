package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 聊天会话表（对应数据库表 t_chat_session）
 */
@Data
@TableName("t_chat_session")
public class ChatSession {
    /** 会话ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 申请ID */
    private Long requestId;

    /** 患者ID */
    private Long patientId;

    /** 康复师ID */
    private Long therapistId;

    /** 会话状态 active/read_only */
    private String status;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 关闭时间 */
    private LocalDateTime closedAt;

}