package com.fitness.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 登录响应
 */
@Data
@AllArgsConstructor
public class LoginResponse {
    private String token;
    private Long userId;
    private String username;
    private String realName;
    private String role;
    /** 是否需要强制修改密码（规则3） */
    private Boolean needChangePassword;
}
