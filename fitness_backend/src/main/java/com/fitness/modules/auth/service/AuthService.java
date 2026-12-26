package com.fitness.modules.auth.service;

import com.fitness.modules.auth.dto.ChangePasswordRequest;
import com.fitness.modules.auth.dto.LoginRequest;
import com.fitness.modules.auth.dto.LoginResponse;
import com.fitness.modules.auth.dto.RegisterPatientRequest;
import com.fitness.modules.auth.dto.RegisterTherapistRequest;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 认证服务接口
 */
public interface AuthService {
    LoginResponse login(LoginRequest request);

    void registerPatient(RegisterPatientRequest request);

    void registerTherapist(RegisterTherapistRequest request, MultipartFile avatar, List<MultipartFile> credentialFiles);

    void changePassword(Long userId, ChangePasswordRequest request);

    Map<String, Object> currentUser(Long userId);

    /** 注册页下拉选项（专业方向等），公开接口 */
    Map<String, Object> registerOptions();

    /** 登录页展示的已发布系统公告（公开接口） */
    List<Map<String, Object>> publishedNotices();
}
