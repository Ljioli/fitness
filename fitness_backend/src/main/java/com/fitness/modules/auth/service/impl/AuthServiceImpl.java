package com.fitness.modules.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.Therapist;
import com.fitness.entity.User;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.modules.auth.dto.LoginRequest;
import com.fitness.modules.auth.dto.LoginResponse;
import com.fitness.modules.auth.service.AuthService;
import com.fitness.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 认证服务实现
 * 校验链：账号存在 → 密码正确 → 启用状态 → 康复师审核状态（规则1）→ 首登改密标志（规则3）
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;
    private final TherapistMapper therapistMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    public LoginResponse login(LoginRequest request) {
        // 1. 查用户
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, request.getUsername()));
        if (user == null) {
            throw new BusinessException(ResultCode.USERNAME_OR_PASSWORD_ERROR);
        }
        // 2. 校验密码
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.USERNAME_OR_PASSWORD_ERROR);
        }
        // 3. 启用状态
        if (user.getEnabled() == null || user.getEnabled() != 1) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
        // 4. 康复师审核状态（规则1：审核通过才能登录）
        boolean needChange = false;
        if ("therapist".equals(user.getRole())) {
            Therapist therapist = therapistMapper.selectOne(new LambdaQueryWrapper<Therapist>()
                    .eq(Therapist::getUserId, user.getId()));
            if (therapist == null || !"approved".equals(therapist.getAuditStatus())) {
                throw new BusinessException(ResultCode.AUDIT_NOT_PASSED);
            }
            // 管理员创建的账号默认激活，首次登录需改密（规则3）
            needChange = Integer.valueOf(1).equals(user.getFirstLogin());
        }
        // 5. 签发 token
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        return new LoginResponse(token, user.getId(), user.getUsername(),
                user.getRealName(), user.getRole(), needChange);
    }
}
