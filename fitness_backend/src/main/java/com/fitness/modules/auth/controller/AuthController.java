package com.fitness.modules.auth.controller;

import com.fitness.common.Result;
import com.fitness.modules.auth.dto.LoginRequest;
import com.fitness.modules.auth.dto.LoginResponse;
import com.fitness.modules.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 认证接口（公开，无需 token）
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    /** 健康检查，便于前端确认后端已启动 */
    @GetMapping("/health")
    public Result<String> health() {
        return Result.ok("fitness-backend is running");
    }
}
