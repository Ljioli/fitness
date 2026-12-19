package com.fitness.modules.auth.service;

import com.fitness.modules.auth.dto.LoginRequest;
import com.fitness.modules.auth.dto.LoginResponse;

/**
 * 认证服务接口
 */
public interface AuthService {
    LoginResponse login(LoginRequest request);
}
