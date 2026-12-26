package com.fitness.modules.auth.controller;

import com.fitness.common.FileStorage;
import com.fitness.common.Result;
import com.fitness.modules.auth.dto.ChangePasswordRequest;
import com.fitness.modules.auth.dto.LoginRequest;
import com.fitness.modules.auth.dto.LoginResponse;
import com.fitness.modules.auth.dto.RegisterPatientRequest;
import com.fitness.modules.auth.dto.RegisterTherapistRequest;
import com.fitness.modules.auth.service.AuthService;
import com.fitness.security.JwtUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 认证接口
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final JwtUtil jwtUtil;
    private final FileStorage fileStorage;

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    /** 注册页选项（公开） */
    @GetMapping("/register/options")
    public Result<Map<String, Object>> registerOptions() {
        return Result.ok(authService.registerOptions());
    }

    /** 登录页已发布公告（公开） */
    @GetMapping("/notices")
    public Result<List<Map<String, Object>>> notices() {
        return Result.ok(authService.publishedNotices());
    }

    /** 患者注册（公开） */
    @PostMapping("/register/patient")
    public Result<Void> registerPatient(@Valid @RequestBody RegisterPatientRequest request) {
        authService.registerPatient(request);
        return Result.ok(null, "注册成功，请登录");
    }

    /**
     * 康复师注册（公开，需管理员审核）
     * multipart/form-data：data 为 JSON 表单信息，avatar 为头像/照片，credentialFiles 为 1-5 份证件文件
     */
    @PostMapping(value = "/register/therapist", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Void> registerTherapist(@Valid @RequestPart("data") RegisterTherapistRequest request,
                                          @RequestPart(value = "avatar", required = false) MultipartFile avatar,
                                          @RequestPart(value = "credentialFiles", required = false) List<MultipartFile> credentialFiles) {
        authService.registerTherapist(request, avatar, credentialFiles);
        return Result.ok(null, "注册申请已提交，请等待管理员审核");
    }

    /** 头像/照片公开展示（仅随机文件名，不含证件材料） */
    @GetMapping("/avatar/{name}")
    public ResponseEntity<byte[]> avatar(@PathVariable String name) {
        FileStorage.FileData data = fileStorage.loadAvatar(name);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(data.contentType()))
                .cacheControl(CacheControl.noCache())
                .header("X-Content-Type-Options", "nosniff")
                .body(data.bytes());
    }

    /** 修改密码（需登录） */
    @PostMapping("/change-password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(jwtUtil.getCurrentUserId(), request);
        return Result.ok(null, "密码修改成功");
    }

    /** 当前登录用户信息（需登录） */
    @GetMapping("/me")
    public Result<Map<String, Object>> me() {
        return Result.ok(authService.currentUser(jwtUtil.getCurrentUserId()));
    }

    /** 健康检查（公开） */
    @GetMapping("/health")
    public Result<String> health() {
        return Result.ok("fitness-backend is running");
    }
}
