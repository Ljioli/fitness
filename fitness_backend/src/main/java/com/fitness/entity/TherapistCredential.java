package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 康复师证件材料表（对应数据库表 t_therapist_credential）
 */
@Data
@TableName("t_therapist_credential")
public class TherapistCredential {
    /** 证件ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 康复师档案ID */
    private Long therapistId;

    /** 证件类型 */
    private String credentialType;

    /** 证件编号 */
    private String credentialNo;

    /** 发证机构 */
    private String issuer;

    /** 有效期（选填） */
    private LocalDate validUntil;

    /** 受控存储随机文件名（不含路径） */
    private String storedName;

    /** 原始文件名（仅展示） */
    private String originalName;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 文件MIME类型 */
    private String contentType;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
