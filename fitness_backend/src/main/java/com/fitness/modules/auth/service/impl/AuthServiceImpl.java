package com.fitness.modules.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.FileStorage;
import com.fitness.common.ResultCode;
import com.fitness.entity.Dict;
import com.fitness.entity.Notice;
import com.fitness.entity.Patient;
import com.fitness.entity.Therapist;
import com.fitness.entity.TherapistCredential;
import com.fitness.entity.User;
import com.fitness.mapper.DictMapper;
import com.fitness.mapper.NoticeMapper;
import com.fitness.mapper.PatientMapper;
import com.fitness.mapper.TherapistCredentialMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.modules.auth.dto.ChangePasswordRequest;
import com.fitness.modules.auth.dto.CredentialMetaRequest;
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
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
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
    private final TherapistCredentialMapper therapistCredentialMapper;
    private final FileStorage fileStorage;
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
    public void registerTherapist(RegisterTherapistRequest request, MultipartFile avatar,
                                  List<MultipartFile> credentialFiles) {
        if (request == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "注册信息不能为空");
        }
        String username = requireText(request.getUsername(), 30, "用户名");
        if (!username.matches("^[A-Za-z0-9_]{3,30}$")) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "用户名需为3-30位字母、数字或下划线");
        }
        checkUsername(username);
        String password = request.getPassword();
        if (password == null || password.length() < 6 || password.length() > 50) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "密码长度需为6-50位");
        }
        String realName = requireText(request.getRealName(), 50, "姓名");
        String phone = requireText(request.getPhone(), 20, "手机号");
        String specialty = requireText(request.getSpecialty(), 100, "专业方向");
        Long specialtyCount = dictMapper.selectCount(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, "specialty")
                .eq(Dict::getDictName, specialty)
                .eq(Dict::getEnabled, 1));
        if (specialtyCount == null || specialtyCount == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的专业方向，请从列表中选择");
        }
        String title = requireText(request.getTitle(), 50, "职称");
        String institution = requireText(request.getInstitution(), 100, "所在机构");
        Integer years = request.getYearsOfExperience();
        if (years == null || years < 0 || years > 80) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "从业年限需为0-80的整数");
        }
        String introduction = requireText(request.getIntroduction(), 1000, "个人简介");

        if (avatar == null || avatar.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "请上传头像或照片");
        }
        List<CredentialMetaRequest> metas = request.getCredentials();
        if (metas == null || metas.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "请至少上传1份证件材料");
        }
        if (metas.size() > 5) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "证件材料最多上传5份");
        }
        if (credentialFiles == null || credentialFiles.size() != metas.size()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "证件材料文件数量与填写信息不一致，请重新选择文件");
        }
        List<ValidatedCredential> validated = new ArrayList<>();
        for (int i = 0; i < metas.size(); i++) {
            CredentialMetaRequest meta = metas.get(i);
            if (meta == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "第" + (i + 1) + "份证件材料信息不完整");
            }
            String type = requireText(meta.getCredentialType(), 50, "证件类型");
            String no = requireText(meta.getCredentialNo(), 100, "证件编号");
            String issuer = requireText(meta.getIssuer(), 100, "发证机构");
            LocalDate validUntil = parseValidUntil(meta.getValidUntil());
            MultipartFile file = credentialFiles.get(i);
            if (file == null || file.isEmpty()) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "第" + (i + 1) + "份证件材料未选择文件");
            }
            validated.add(new ValidatedCredential(type, no, issuer, validUntil, file));
        }

        List<String> storedFiles = new ArrayList<>();
        try {
            FileStorage.StoredFile storedAvatar = fileStorage.storeAvatar(avatar);
            storedFiles.add(FileStorage.AVATAR_DIR + "/" + storedAvatar.storedName());
            List<FileStorage.StoredFile> storedCredentials = new ArrayList<>();
            for (ValidatedCredential vc : validated) {
                FileStorage.StoredFile sf = fileStorage.storeCredential(vc.file());
                storedFiles.add(FileStorage.CREDENTIAL_DIR + "/" + sf.storedName());
                storedCredentials.add(sf);
            }

            User user = new User();
            user.setUsername(username);
            user.setPassword(passwordEncoder.encode(password));
            user.setRealName(realName);
            user.setPhone(phone);
            user.setAvatarUrl("/api/auth/avatar/" + storedAvatar.storedName());
            user.setRole("therapist");
            user.setEnabled(1);
            user.setFirstLogin(0);
            userMapper.insert(user);

            Therapist therapist = new Therapist();
            therapist.setUserId(user.getId());
            therapist.setSpecialty(specialty);
            therapist.setTitle(title);
            therapist.setInstitution(institution);
            therapist.setYearsOfExperience(years);
            therapist.setIntroduction(introduction);
            therapist.setAuditStatus("pending");
            therapist.setSource("self_register");
            therapistMapper.insert(therapist);

            for (int i = 0; i < validated.size(); i++) {
                ValidatedCredential vc = validated.get(i);
                FileStorage.StoredFile sf = storedCredentials.get(i);
                TherapistCredential credential = new TherapistCredential();
                credential.setTherapistId(therapist.getId());
                credential.setCredentialType(vc.type());
                credential.setCredentialNo(vc.no());
                credential.setIssuer(vc.issuer());
                credential.setValidUntil(vc.validUntil());
                credential.setStoredName(sf.storedName());
                credential.setOriginalName(sf.originalName());
                credential.setFileSize(sf.size());
                credential.setContentType(sf.contentType());
                therapistCredentialMapper.insert(credential);
            }
        } catch (RuntimeException e) {
            // 数据库事务回滚时同步清理已写入的受控文件，避免孤儿文件
            for (String path : storedFiles) {
                int idx = path.indexOf('/');
                String dir = path.substring(0, idx);
                String name = path.substring(idx + 1);
                if (FileStorage.AVATAR_DIR.equals(dir)) {
                    fileStorage.deleteAvatarQuietly(name);
                } else {
                    fileStorage.deleteCredentialQuietly(name);
                }
            }
            throw e;
        }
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

    private static String requireText(String value, int maxLength, String label) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), label + "不能为空");
        }
        if (text.length() > maxLength) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), label + "不能超过" + maxLength + "个字符");
        }
        return text;
    }

    private static LocalDate parseValidUntil(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "有效期格式应为 yyyy-MM-dd");
        }
    }

    private record ValidatedCredential(String type, String no, String issuer,
                                       LocalDate validUntil, MultipartFile file) {
    }
}
