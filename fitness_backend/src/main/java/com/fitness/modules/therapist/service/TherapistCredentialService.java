package com.fitness.modules.therapist.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.FileStorage;
import com.fitness.common.ResultCode;
import com.fitness.entity.Therapist;
import com.fitness.entity.TherapistCredential;
import com.fitness.mapper.TherapistCredentialMapper;
import com.fitness.mapper.TherapistMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 康复师证件材料查询与鉴权读取：
 * 仅管理员和证件所属康复师本人可读取证件文件；患者及其他角色一律拒绝。
 */
@Service
@RequiredArgsConstructor
public class TherapistCredentialService {

    private final TherapistCredentialMapper credentialMapper;
    private final TherapistMapper therapistMapper;
    private final FileStorage fileStorage;

    public List<Map<String, Object>> listByTherapist(Long therapistId) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (therapistId == null) {
            return result;
        }
        List<TherapistCredential> list = credentialMapper.selectList(new LambdaQueryWrapper<TherapistCredential>()
                .eq(TherapistCredential::getTherapistId, therapistId)
                .orderByAsc(TherapistCredential::getId));
        if (list == null) {
            return result;
        }
        for (TherapistCredential c : list) {
            result.add(credentialMap(c));
        }
        return result;
    }

    public Map<String, Object> credentialMap(TherapistCredential c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("credentialType", c.getCredentialType());
        m.put("credentialNo", c.getCredentialNo());
        m.put("issuer", c.getIssuer());
        m.put("validUntil", c.getValidUntil());
        m.put("originalName", c.getOriginalName());
        m.put("fileSize", c.getFileSize());
        m.put("contentType", c.getContentType());
        m.put("hasFile", c.getStoredName() != null && !c.getStoredName().isBlank());
        return m;
    }

    /**
     * 读取证件文件：管理员可读全部；康复师仅可读本人名下证件；患者/未登录/其他角色拒绝。
     */
    public FileStorage.FileData loadFile(Long credentialId, Long userId, String role) {
        TherapistCredential credential = credentialId == null ? null : credentialMapper.selectById(credentialId);
        if (credential == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "证件材料不存在");
        }
        boolean allowed = "admin".equals(role);
        if (!allowed && "therapist".equals(role) && userId != null) {
            Therapist therapist = therapistMapper.selectOne(new LambdaQueryWrapper<Therapist>()
                    .eq(Therapist::getUserId, userId));
            allowed = therapist != null && therapist.getId() != null
                    && therapist.getId().equals(credential.getTherapistId());
        }
        if (!allowed) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "无权查看该证件材料");
        }
        return fileStorage.loadCredential(credential.getStoredName());
    }
}
