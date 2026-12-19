package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 公告表（对应数据库表 t_notice）
 */
@Data
@TableName("t_notice")
public class Notice {
    /** 公告ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 公告标题 */
    private String title;

    /** 公告正文 */
    private String content;

    /** 是否发布 */
    private Integer enabled;

    /** 创建时间 */
    private LocalDateTime createdAt;

}