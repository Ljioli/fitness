package com.fitness.modules.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.Dict;
import com.fitness.entity.Notice;
import com.fitness.entity.Patient;
import com.fitness.entity.Therapist;
import com.fitness.entity.User;
import com.fitness.mapper.DictMapper;
import com.fitness.mapper.NoticeMapper;
import com.fitness.mapper.PatientMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.modules.auth.dto.ChangePasswordRequest;
import com.fitness.modules.auth.dto.LoginRequest;
import com.fitness.modules.auth.dto.LoginResponse;
import com.fitness.modules.auth.dto.RegisterPatientRequest;
import com.fitness.modules.auth.dto.RegisterTherapistRequest;
import com.fitness.modules.auth.service.AuthService;
import com.fitness.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 认证服务实现
 * 校验链：账号存在 → 密码正确 → 启用状态 → 康复师审核状态 → 首登改密标志
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;
    private final PatientMapper patientMapper;
    private final TherapistMapper therapistMapper;
    private final DictMapper dictMapper;
    private final NoticeMapper noticeMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    public LoginResponse login(LoginRequest request) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, request.getUsername()));
        if (user == null) {
            throw new BusinessException(ResultCode.USERNAME_OR_PASSWORD_ERROR);
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.USERNAME_OR_PASSWORD_ERROR);
        }
        if (user.getEnabled() == null || user.getEnabled() != 1) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
        if ("therapist".equals(user.getRole())) {
            Therapist therapist = therapistMapper.selectOne(new LambdaQueryWrapper<Therapist>()
                    .eq(Therapist::getUserId, user.getId()));
            if (therapist == null || !"approved".equals(therapist.getAuditStatus())) {
                throw new BusinessException(ResultCode.AUDIT_NOT_PASSED);
            }
        }
        boolean needChange = Integer.valueOf(1).equals(user.getFirstLogin());
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        return new LoginResponse(token, user.getId(), user.getUsername(),
                user.getRealName(), user.getRole(), needChange);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void registerPatient(RegisterPatientRequest request) {
        checkUsername(request.getUsername());
        User user = new User();
        user.setUsername(request.getUsername().trim());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName().trim());
        user.setPhone(request.getPhone());
        user.setRole("patient");
        user.setEnabled(1);
        user.setFirstLogin(0);
        userMapper.insert(user);

        Patient patient = new Patient();
        patient.setUserId(user.getId());
        patient.setGender(request.getGender());
        patient.setMedicalHistory(request.getMedicalHistory());
        patient.setProfileCompleted(0);
        patientMapper.insert(patient);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void registerTherapist(RegisterTherapistRequest request) {
        checkUsername(request.getUsername());
        String specialty = request.getSpecialty() == null ? "" : request.getSpecialty().trim();
        Long specialtyCount = dictMapper.selectCount(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, "specialty")
                .eq(Dict::getDictName, specialty)
                .eq(Dict::getEnabled, 1));
        if (specialtyCount == null || specialtyCount == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的专业方向，请从列表中选择");
        }
        User user = new User();
        user.setUsername(request.getUsername().trim());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName().trim());
        user.setPhone(request.getPhone());
        user.setRole("therapist");
        user.setEnabled(1);
        user.setFirstLogin(0);
        userMapper.insert(user);

        Therapist therapist = new Therapist();
        therapist.setUserId(user.getId());
        therapist.setSpecialty(specialty);
        therapist.setTitle(request.getTitle());
        therapist.setIntroduction(request.getIntroduction());
        therapist.setAuditStatus("pending");
        therapist.setSource("self_register");
        therapistMapper.insert(therapist);
    }

    @Override
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "原密码不正确");
        }
        if (request.getOldPassword().equals(request.getNewPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "新密码不能与原密码相同");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setFirstLogin(0);
        userMapper.updateById(user);
    }

    @Override
    public Map<String, Object> currentUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", user.getId());
        m.put("username", user.getUsername());
        m.put("realName", user.getRealName());
        m.put("role", user.getRole());
        m.put("needChangePassword", Integer.valueOf(1).equals(user.getFirstLogin()));
        return m;
    }

    @Override
    public Map<String, Object> registerOptions() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("specialties", dictMapper.selectList(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, "specialty")
                .eq(Dict::getEnabled, 1)
                .orderByAsc(Dict::getSort)).stream().map(Dict::getDictName).toList());
        m.put("genders", List.of("男", "女", "其他"));
        return m;
    }

    @Override
    public List<Map<String, Object>> publishedNotices() {
        List<Notice> list = noticeMapper.selectList(new LambdaQueryWrapper<Notice>()
                .eq(Notice::getEnabled, 1)
                .orderByDesc(Notice::getCreatedAt)
                .orderByDesc(Notice::getId)
                .last("LIMIT 5"));
        List<Map<String, Object>> result = new ArrayList<>();
        if (list == null) {
            return result;
        }
        for (Notice n : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", n.getId());
            m.put("title", n.getTitle());
            m.put("content", n.getContent());
            m.put("createdAt", n.getCreatedAt());
            result.add(m);
        }
        return result;
    }

    private void checkUsername(String username) {
        String name = username == null ? "" : username.trim();
        Long count = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, name));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "用户名已存在，请更换");
        }
    }
}
