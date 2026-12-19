package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 用户表（对应数据库表 t_user）
 */
@Data
@TableName("t_user")
public class User {
    /** 用户ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 登录账号 */
    private String username;

    /** 密码BCrypt */
    private String password;

    /** 真实姓名 */
    private String realName;

    /** 手机号 */
    private String phone;

    /** 头像URL */
    private String avatarUrl;

    /** 角色 patient/therapist/admin */
    private String role;

    /** 启用状态 0禁用1启用 */
    private Integer enabled;

    /** 首登改密 0否1是 */
    private Integer firstLogin;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

}