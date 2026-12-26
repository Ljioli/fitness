package com.fitness.modules.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.Dict;
import com.fitness.entity.OperationLog;
import com.fitness.entity.Therapist;
import com.fitness.entity.TherapistCredential;
import com.fitness.entity.User;
import com.fitness.mapper.DictMapper;
import com.fitness.mapper.OperationLogMapper;
import com.fitness.mapper.TherapistCredentialMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.modules.admin.dto.TherapistCredentialUpdateRequest;
import com.fitness.modules.admin.dto.UpdateTherapistRequest;
import com.fitness.modules.therapist.service.TherapistCredentialService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 管理员康复师详情抽屉：详情查询（含证件材料与审核信息）与资料编辑（不含密码）。
 */
@Service
@RequiredArgsConstructor
public class AdminTherapistDetailService {

    private final UserMapper userMapper;
    private final TherapistMapper therapistMapper;
    private final TherapistCredentialMapper credentialMapper;
    private final DictMapper dictMapper;
    private final OperationLogMapper operationLogMapper;
    private final TherapistCredentialService credentialService;

    public Map<String, Object> detail(Long therapistId) {
        Therapist t = therapistId == null ? null : therapistMapper.selectById(therapistId);
        if (t == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "康复师不存在");
        }
        User u = userMapper.selectById(t.getUserId());
        if (u == null || !"therapist".equals(u.getRole())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "康复师不存在");
        }
        String statusKey = statusKey(t, u);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("therapistId", t.getId());
        m.put("id", t.getId());
        m.put("userId", u.getId());
        m.put("username", u.getUsername());
        m.put("realName", u.getRealName());
        m.put("name", u.getRealName());
        m.put("phone", u.getPhone());
        m.put("avatarUrl", u.getAvatarUrl());
        m.put("specialty", t.getSpecialty());
        m.put("title", t.getTitle());
        m.put("institution", t.getInstitution());
        m.put("yearsOfExperience", t.getYearsOfExperience());
        m.put("introduction", t.getIntroduction());
        m.put("auditStatus", t.getAuditStatus());
        m.put("auditStatusText", auditText(t.getAuditStatus()));
        m.put("statusKey", statusKey);
        m.put("statusKeyText", statusText(statusKey));
        m.put("auditRemark", t.getAuditRemark());
        m.put("source", t.getSource());
        m.put("sourceText", "admin_created".equals(t.getSource()) ? "管理员创建" : "自主注册");
        m.put("enabled", u.getEnabled());
        m.put("firstLogin", u.getFirstLogin());
        m.put("createdAt", t.getCreatedAt());
        m.put("submitAt", t.getCreatedAt());
        m.put("auditorId", t.getAuditorId());
        User auditor = t.getAuditorId() == null ? null : userMapper.selectById(t.getAuditorId());
        m.put("auditorName", auditor == null ? null
                : (isBlank(auditor.getRealName()) ? auditor.getUsername() : auditor.getRealName()));
        m.put("auditedAt", t.getAuditedAt());
        m.put("credentials", credentialService.listByTherapist(t.getId()));
        return m;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> update(Long operatorId, Long therapistId, UpdateTherapistRequest req) {
        if (req == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "编辑内容不能为空");
        }
        Therapist t = therapistId == null ? null : therapistMapper.selectById(therapistId);
        if (t == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "康复师不存在");
        }
        User u = userMapper.selectById(t.getUserId());
        if (u == null || !"therapist".equals(u.getRole())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "康复师不存在");
        }

        String realName = requireText(req.getRealName(), 50, "姓名");
        String phone = requireText(req.getPhone(), 20, "手机号");
        String institution = requireText(req.getInstitution(), 100, "所在机构");
        String title = requireText(req.getTitle(), 50, "职称");
        String specialty = requireText(req.getSpecialty(), 100, "专业方向");
        Long specialtyCount = dictMapper.selectCount(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, "specialty")
                .eq(Dict::getDictName, specialty)
                .eq(Dict::getEnabled, 1));
        if (specialtyCount == null || specialtyCount == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的专业方向，请从列表中选择");
        }
        Integer years = req.getYearsOfExperience();
        if (years == null || years < 0 || years > 80) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "从业年限需为0-80的整数");
        }
        String introduction = requireText(req.getIntroduction(), 1000, "个人简介");

        List<TherapistCredentialUpdateRequest> credReqs = req.getCredentials() == null ? List.of() : req.getCredentials();
        Set<Long> seen = new HashSet<>();
        List<CredentialUpdate> credUpdates = new ArrayList<>();
        for (int i = 0; i < credReqs.size(); i++) {
            TherapistCredentialUpdateRequest cr = credReqs.get(i);
            if (cr == null || cr.getId() == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "第" + (i + 1) + "份证件材料缺少证件ID");
            }
            if (!seen.add(cr.getId())) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "证件材料ID重复");
            }
            TherapistCredential existing = credentialMapper.selectById(cr.getId());
            if (existing == null || !t.getId().equals(existing.getTherapistId())) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "证件材料不存在或不属于该康复师");
            }
            String type = requireText(cr.getCredentialType(), 50, "证件类型");
            String no = requireText(cr.getCredentialNo(), 100, "证件编号");
            String issuer = requireText(cr.getIssuer(), 100, "发证机构");
            LocalDate validUntil = parseValidUntil(cr.getValidUntil());
            credUpdates.add(new CredentialUpdate(existing.getId(), type, no, issuer, validUntil));
        }

        LocalDateTime now = LocalDateTime.now();
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, u.getId())
                .set(User::getRealName, realName)
                .set(User::getPhone, phone)
                .set(User::getUpdatedAt, now));
        therapistMapper.update(null, new LambdaUpdateWrapper<Therapist>()
                .eq(Therapist::getId, t.getId())
                .set(Therapist::getSpecialty, specialty)
                .set(Therapist::getTitle, title)
                .set(Therapist::getInstitution, institution)
                .set(Therapist::getYearsOfExperience, years)
                .set(Therapist::getIntroduction, introduction)
                .set(Therapist::getUpdatedAt, now));
        for (CredentialUpdate cu : credUpdates) {
            credentialMapper.update(null, new LambdaUpdateWrapper<TherapistCredential>()
                    .eq(TherapistCredential::getId, cu.id())
                    .eq(TherapistCredential::getTherapistId, t.getId())
                    .set(TherapistCredential::getCredentialType, cu.type())
                    .set(TherapistCredential::getCredentialNo, cu.no())
                    .set(TherapistCredential::getIssuer, cu.issuer())
                    .set(TherapistCredential::getValidUntil, cu.validUntil())
                    .set(TherapistCredential::getUpdatedAt, now));
        }
        log(operatorId, "编辑康复师资料", "康复师 " + u.getUsername() + "（" + realName + "，ID " + u.getId() + "）"
                + (credUpdates.isEmpty() ? "" : "，更新证件文字信息 " + credUpdates.size() + " 份"));
        return detail(therapistId);
    }

    private void log(Long operatorId, String operation, String detail) {
        OperationLog log = new OperationLog();
        log.setOperatorId(operatorId);
        log.setOperation(operation);
        log.setDetail(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail);
        operationLogMapper.insert(log);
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

    private static String statusKey(Therapist t, User u) {
        if (u.getEnabled() == null || u.getEnabled() != 1) {
            return "disabled";
        }
        String audit = t.getAuditStatus() == null ? "" : t.getAuditStatus();
        if (List.of("pending", "approved", "rejected").contains(audit)) {
            return audit;
        }
        return "pending";
    }

    private static String statusText(String key) {
        if ("approved".equals(key)) return "已通过";
        if ("rejected".equals(key)) return "已驳回";
        if ("disabled".equals(key)) return "已停用";
        if ("pending".equals(key)) return "待审核";
        return key == null ? "" : key;
    }

    private static String auditText(String status) {
        if ("approved".equals(status)) return "已通过";
        if ("rejected".equals(status)) return "已驳回";
        if ("pending".equals(status)) return "待审核";
        return status == null ? "" : status;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private record CredentialUpdate(Long id, String type, String no, String issuer, LocalDate validUntil) {
    }
}
