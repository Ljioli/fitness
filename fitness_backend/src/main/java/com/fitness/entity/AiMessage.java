package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * AI咨询消息表（对应数据库表 t_ai_message）
 */
@Data
@TableName("t_ai_message")
public class AiMessage {
    /** 消息ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 会话ID */
    private Long sessionId;

    /** 角色 user/assistant */
    private String role;

    /** 消息内容 */
    private String content;

    /** 引用来源JSON */
    private String sources;

    /** 风险等级 */
    private String riskLevel;

    /** 创建时间 */
    private LocalDateTime createdAt;

}