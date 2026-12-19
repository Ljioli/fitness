package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 聊天消息表（对应数据库表 t_chat_message）
 */
@Data
@TableName("t_chat_message")
public class ChatMessage {
    /** 消息ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 会话ID */
    private Long sessionId;

    /** 发送者用户ID */
    private Long senderId;

    /** 发送角色 */
    private String senderRole;

    /** 消息内容 */
    private String content;

    /** 类型 */
    private String msgType;

    /** 是否已读 */
    private Integer isRead;

    /** 发送时间 */
    private LocalDateTime createdAt;

}