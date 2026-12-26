package com.fitness.modules.patient.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.common.BizConstants;
import com.fitness.common.KnowledgeSupport;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.Authorization;
import com.fitness.entity.DiscomfortRecord;
import com.fitness.entity.Dict;
import com.fitness.entity.ExerciseRecord;
import com.fitness.entity.Guidance;
import com.fitness.entity.HelpRequest;
import com.fitness.entity.KnowledgeDoc;
import com.fitness.entity.Patient;
import com.fitness.entity.StageSummary;
import com.fitness.entity.Therapist;
import com.fitness.entity.User;
import com.fitness.mapper.AuthorizationMapper;
import com.fitness.mapper.DictMapper;
import com.fitness.mapper.DiscomfortRecordMapper;
import com.fitness.mapper.ExerciseRecordMapper;
import com.fitness.mapper.GuidanceMapper;
import com.fitness.mapper.HelpRequestMapper;
import com.fitness.mapper.KnowledgeDocMapper;
import com.fitness.mapper.PatientMapper;
import com.fitness.mapper.StageSummaryMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.modules.patient.dto.CreateRequestRequest;
import com.fitness.modules.patient.dto.ProfileUpdateRequest;
import com.fitness.modules.patient.dto.RehabProfileRequest;
import com.fitness.entity.RiskAlert;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
// [冗余清理 2026-12-22] 未使用的 import，已注释：import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PatientService {

    private final UserMapper userMapper;
    private final PatientMapper patientMapper;
    private final TherapistMapper therapistMapper;
    private final HelpRequestMapper helpRequestMapper;
    private final AuthorizationMapper authorizationMapper;
    private final ExerciseRecordMapper exerciseRecordMapper;
    private final DiscomfortRecordMapper discomfortRecordMapper;
    private final GuidanceMapper guidanceMapper;
    private final StageSummaryMapper stageSummaryMapper;
    private final KnowledgeDocMapper knowledgeDocMapper;
    private final DictMapper dictMapper;
    private final RehabProfileSupport rehabProfileSupport;
    private final RehabRecordSupport rehabRecordSupport;
    private final RiskService riskService;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final Set<String> AUTH_TYPES = Set.of("basic", "exercise", "discomfort", "ai_summary");
    private static final List<String> AUTH_ORDER = List.of("basic", "exercise", "discomfort", "ai_summary");
    private static final List<String> OPTIONAL_AUTH_TYPES = List.of("exercise", "discomfort", "ai_summary");
    private static final String AUTH_RULE_TEXT =
            "授权范围包含申请提交前30天及服务期间持续更新的数据；您可随时撤销或恢复运动记录、不适记录、阶段总结等可选授权（基本资料默认授权且不可撤销）；服务完成后，康复师默认不能查看完成后新增的数据。";
    private static final Set<Integer> SUMMARY_PERIOD_DAYS = Set.of(7, 14, 30);
    private static final int SUMMARY_MIN_RECORDS = 3;
    private static final int SUMMARY_CONTENT_MAX = 4000;
    private static final String SUMMARY_GENERATED_TYPE = "rule";
    private static final String SUMMARY_STATUS_ACTIVE = "active";
    private static final String SUMMARY_STATUS_EXPIRED = "expired";

    public Patient requirePatient(Long userId) {
        Patient p = patientMapper.selectOne(new LambdaQueryWrapper<Patient>().eq(Patient::getUserId, userId));
        if (p == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "患者档案不存在");
        }
        return p;
    }

    private User requireUser(Long userId) {
        User u = userMapper.selectById(userId);
        if (u == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return u;
    }

    // ================= 个人资料 =================

    public Map<String, Object> profile(Long userId) {
        User user = requireUser(userId);
        Patient patient = requirePatient(userId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", user.getId());
        m.put("username", user.getUsername());
        m.put("realName", user.getRealName());
        m.put("phone", user.getPhone());
        m.put("avatarUrl", user.getAvatarUrl());
        m.put("gender", patient.getGender());
        m.put("birthDate", patient.getBirthDate());
        m.put("height", patient.getHeight());
        m.put("weight", patient.getWeight());
        m.put("medicalHistory", patient.getMedicalHistory());
        m.putAll(rehabProfileSupport.rehabFields(patient));
        m.putAll(rehabProfileSupport.rehabOptions());
        return m;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateProfile(Long userId, ProfileUpdateRequest req) {
        User user = requireUser(userId);
        Patient patient = requirePatient(userId);
        String realName = req.getRealName() == null ? "" : req.getRealName().trim();
        if (realName.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "姓名不能为空");
        }
        if (req.getHeight() != null && (req.getHeight().compareTo(BigDecimal.valueOf(50)) < 0
                || req.getHeight().compareTo(BigDecimal.valueOf(250)) > 0)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "身高需在50-250cm之间");
        }
        if (req.getWeight() != null && (req.getWeight().compareTo(BigDecimal.valueOf(20)) < 0
                || req.getWeight().compareTo(BigDecimal.valueOf(300)) > 0)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "体重需在20-300kg之间");
        }
        LocalDate birthDate = null;
        if (req.getBirthDate() != null && !req.getBirthDate().isBlank()) {
            birthDate = parseDate(req.getBirthDate(), "出生日期格式应为yyyy-MM-dd");
            if (birthDate.isAfter(LocalDate.now())) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "出生日期不能晚于今天");
            }
        }
        userMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getRealName, realName)
                .set(User::getPhone, req.getPhone())
                .set(User::getUpdatedAt, LocalDateTime.now()));
        patientMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Patient>()
                .eq(Patient::getId, patient.getId())
                .set(Patient::getGender, req.getGender())
                .set(Patient::getBirthDate, birthDate)
                .set(Patient::getHeight, req.getHeight())
                .set(Patient::getWeight, req.getWeight())
                .set(Patient::getMedicalHistory, req.getMedicalHistory())
                .set(Patient::getUpdatedAt, LocalDateTime.now()));
        return profile(userId);
    }

    /**
     * 保存当前康复档案。
     * 校验：受伤部位/康复阶段必须为启用字典编码；损伤类型必填；
     * 日期不能晚于今天；手术日期不能早于受伤日期。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateRehabProfile(Long userId, RehabProfileRequest req) {
        Patient patient = requirePatient(userId);
        String injuryPart = rehabProfileSupport.requireValidCode(
                RehabProfileSupport.DICT_INJURY_PART, req.getInjuryPart(),
                "请选择受伤部位", "受伤部位不在可选范围内，请重新选择");
        String rehabStage = rehabProfileSupport.requireValidCode(
                RehabProfileSupport.DICT_REHAB_STAGE, req.getRehabStage(),
                "请选择康复阶段", "康复阶段不在可选范围内，请重新选择");

        String injuryType = trimToNull(req.getInjuryType());
        if (injuryType == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "请填写损伤类型");
        }
        if (injuryType.length() > 100) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "损伤类型不能超过100字");
        }

        LocalDate today = LocalDate.now();
        LocalDate injuryDate = parseOptionalDate(req.getInjuryDate(),
                "受伤日期格式应为yyyy-MM-dd", "受伤日期不能晚于今天", today);
        LocalDate surgeryDate = parseOptionalDate(req.getSurgeryDate(),
                "手术日期格式应为yyyy-MM-dd", "手术日期不能晚于今天", today);
        if (injuryDate != null && surgeryDate != null && surgeryDate.isBefore(injuryDate)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "手术日期不能早于受伤日期");
        }

        String rehabGoal = limitOptional(req.getRehabGoal(), 500, "康复目标");
        String contraindications = limitOptional(req.getContraindications(), 500, "禁忌事项");
        String currentSymptoms = limitOptional(req.getCurrentSymptoms(), 500, "当前主要症状");
        String allergyHistory = limitOptional(req.getAllergyHistory(), 255, "过敏史");

        patientMapper.update(null, new LambdaUpdateWrapper<Patient>()
                .eq(Patient::getId, patient.getId())
                .set(Patient::getInjuryPart, injuryPart)
                .set(Patient::getInjuryType, injuryType)
                .set(Patient::getInjuryDate, injuryDate)
                .set(Patient::getSurgeryDate, surgeryDate)
                .set(Patient::getRehabStage, rehabStage)
                .set(Patient::getRehabGoal, rehabGoal)
                .set(Patient::getContraindications, contraindications)
                .set(Patient::getCurrentSymptoms, currentSymptoms)
                .set(Patient::getAllergyHistory, allergyHistory)
                .set(Patient::getProfileCompleted, 1)
                .set(Patient::getUpdatedAt, LocalDateTime.now()));
        return profile(userId);
    }

    // ================= 首页 =================

    public Map<String, Object> home(Long userId) {
        Patient patient = requirePatient(userId);
        long exCount = exerciseRecordMapper.selectCount(new LambdaQueryWrapper<ExerciseRecord>()
                .eq(ExerciseRecord::getPatientId, patient.getId()));
        long disCount = discomfortRecordMapper.selectCount(new LambdaQueryWrapper<DiscomfortRecord>()
                .eq(DiscomfortRecord::getPatientId, patient.getId()));
        long reqCount = helpRequestMapper.selectCount(new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getPatientId, patient.getId()));
        long servingCount = helpRequestMapper.selectCount(new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getPatientId, patient.getId())
                .eq(HelpRequest::getStatus, "serving"));
        long summaryCount = stageSummaryMapper.selectCount(new LambdaQueryWrapper<StageSummary>()
                .eq(StageSummary::getPatientId, patient.getId()));

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("records", exCount + disCount);
        stats.put("requests", reqCount);
        stats.put("serving", servingCount);
        stats.put("summaries", summaryCount);

        // 模块4：未处理的中高风险提醒（待处理 + 已求助，尚未被康复师处理；高风险优先再按提交时间倒序）
        List<Map<String, Object>> riskAlerts = riskService.patientActiveAlerts(userId);
        long highRiskCount = riskAlerts.stream().filter(a -> "high".equals(a.get("riskLevel"))).count();
        stats.put("riskAlerts", riskAlerts.size());
        stats.put("highRiskAlerts", highRiskCount);

        List<Map<String, Object>> therapists = therapists(null, null);
        // 模块7：首页知识按患者康复档案排序并附带推荐依据
        List<Map<String, Object>> knowledge = knowledgeList(patient, null, null, null, null, null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stats", stats);
        result.put("riskAlerts", riskAlerts);
        result.put("therapists", therapists.size() > 3 ? therapists.subList(0, 3) : therapists);
        result.put("knowledge", knowledge.size() > 3 ? knowledge.subList(0, 3) : knowledge);
        Map<String, Object> rehab = new LinkedHashMap<>();
        rehab.put("completed", rehabProfileSupport.isCoreComplete(patient));
        rehab.put("percent", rehabProfileSupport.completeness(patient).get("percent"));
        rehab.put("rehabStatusText", rehabProfileSupport.rehabStatusText(patient));
        rehab.put("rehabSummary", rehabProfileSupport.rehabSummary(patient));
        result.put("rehabProfile", rehab);
        return result;
    }

    // ================= 康复师 =================

    public List<Map<String, Object>> therapists(String keyword, String specialty) {
        List<Therapist> all = therapistMapper.selectList(new LambdaQueryWrapper<Therapist>()
                .eq(Therapist::getAuditStatus, "approved")
                .orderByAsc(Therapist::getId));
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Therapist t : all) {
            User u = userMapper.selectById(t.getUserId());
            if (u == null || u.getEnabled() == null || u.getEnabled() != 1) {
                continue;
            }
            if (specialty != null && !specialty.isBlank() && !specialty.equals(t.getSpecialty())) {
                continue;
            }
            String name = u.getRealName() == null ? "" : u.getRealName();
            if (!kw.isEmpty()) {
                String haystack = (name + " " + nullToEmpty(t.getSpecialty()) + " " + nullToEmpty(t.getTitle())
                        + " " + nullToEmpty(t.getIntroduction())).toLowerCase();
                if (!haystack.contains(kw)) {
                    continue;
                }
            }
            result.add(therapistMap(t, u));
        }
        return result;
    }

    public Map<String, Object> therapistDetail(Long therapistId) {
        Therapist t = therapistMapper.selectById(therapistId);
        if (t == null || !"approved".equals(t.getAuditStatus())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "康复师信息不存在或未通过审核");
        }
        User u = userMapper.selectById(t.getUserId());
        if (u == null || u.getEnabled() == null || u.getEnabled() != 1) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "康复师信息不存在或已停用");
        }
        return therapistMap(t, u);
    }

    private Map<String, Object> therapistMap(Therapist t, User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("name", u.getRealName());
        m.put("avatarUrl", u.getAvatarUrl());
        m.put("title", t.getTitle());
        m.put("specialty", t.getSpecialty());
        m.put("introduction", t.getIntroduction());
        m.put("source", t.getSource());
        long completed = helpRequestMapper.selectCount(new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getTherapistId, t.getId())
                .eq(HelpRequest::getStatus, "completed"));
        m.put("completedCount", completed);
        return m;
    }

    // ================= 求助申请 =================

    public List<Map<String, Object>> requests(Long userId) {
        return requests(userId, false);
    }

    /**
     * 患者求助列表：默认隐藏已撤回申请；includeWithdrawn=true 时包含已撤回记录（仅用于审计回顾）。
     */
    public List<Map<String, Object>> requests(Long userId, Boolean includeWithdrawn) {
        Patient patient = requirePatient(userId);
        LambdaQueryWrapper<HelpRequest> qw = new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getPatientId, patient.getId())
                .orderByDesc(HelpRequest::getCreatedAt)
                .orderByDesc(HelpRequest::getId);
        if (!Boolean.TRUE.equals(includeWithdrawn)) {
            qw.ne(HelpRequest::getStatus, "withdrawn");
        }
        List<HelpRequest> list = helpRequestMapper.selectList(qw);
        List<Map<String, Object>> result = new ArrayList<>();
        if (list == null) {
            return result;
        }
        for (HelpRequest r : list) {
            result.add(requestMap(r));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createRequest(Long userId, CreateRequestRequest req) {
        Patient patient = requirePatient(userId);
        Therapist therapist = therapistMapper.selectById(req.getTherapistId());
        if (therapist == null || !"approved".equals(therapist.getAuditStatus())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "康复师不存在或未通过审核");
        }
        User tUser = userMapper.selectById(therapist.getUserId());
        if (tUser == null || tUser.getEnabled() == null || tUser.getEnabled() != 1) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "该康复师账号已停用，请选择其他康复师");
        }
        String desc = req.getDescription() == null ? "" : req.getDescription().trim();
        if (desc.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "请填写康复诉求");
        }
        if (desc.length() > 1000) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "求助描述不能超过1000字");
        }
        String requestType = req.getRequestType() == null || req.getRequestType().isBlank()
                ? "other" : req.getRequestType().trim();
        if (!BizConstants.REQUEST_TYPE_TEXT.containsKey(requestType)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的问题类型");
        }
        String urgency = req.getUrgency() == null || req.getUrgency().isBlank()
                ? "normal" : req.getUrgency().trim();
        if (!BizConstants.URGENCY_TEXT.containsKey(urgency)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的紧急程度");
        }
        Set<String> types = new LinkedHashSet<>();
        types.add("basic");
        if (req.getAuthTypes() != null) {
            for (String t : req.getAuthTypes()) {
                if (t == null) {
                    continue;
                }
                if (!AUTH_TYPES.contains(t)) {
                    throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的授权类型：" + t);
                }
                types.add(t);
            }
        }
        Long active = helpRequestMapper.selectCount(new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getPatientId, patient.getId())
                .eq(HelpRequest::getTherapistId, therapist.getId())
                .in(HelpRequest::getStatus, "pending", "serving"));
        if (active != null && active > 0) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "您与该康复师已有进行中的求助申请，请勿重复提交");
        }
        // 模块6：关联阶段总结必须属于本人、仍有效且同时授权 ai_summary，避免“关联即越权查看”
        Long summaryId = req.getSummaryId();
        if (summaryId != null) {
            StageSummary summary = stageSummaryMapper.selectById(summaryId);
            if (summary == null || !patient.getId().equals(summary.getPatientId())) {
                throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "阶段总结不存在");
            }
            if (SUMMARY_STATUS_EXPIRED.equals(summary.getStatus())) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "该阶段总结已过期，无法关联");
            }
            if (!types.contains("ai_summary")) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "关联阶段总结需同时授权查看阶段总结");
            }
        }
        // 模块4/6：一键求助（带 alertId/riskAlertId）必须由患者显式确认授权范围，且对应预警处于待处理状态
        Long alertId = req.getAlertId() != null ? req.getAlertId() : req.getRiskAlertId();
        RiskAlert riskAlert = null;
        if (alertId != null) {
            if (!Boolean.TRUE.equals(req.getRiskAuthConfirmed())) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "请确认授权范围后再发起一键求助");
            }
            riskAlert = riskService.requireHelpableAlert(patient.getId(), alertId);
        }

        HelpRequest request = new HelpRequest();
        request.setPatientId(patient.getId());
        request.setTherapistId(therapist.getId());
        request.setDescription(desc);
        request.setRequestType(requestType);
        request.setUrgency(urgency);
        request.setRiskAlertId(riskAlert == null ? null : riskAlert.getId());
        request.setSummaryId(summaryId);
        request.setStatus("pending");
        LocalDateTime now = LocalDateTime.now();
        request.setCreatedAt(now);
        request.setUpdatedAt(now);
        helpRequestMapper.insert(request);
        for (String type : types) {
            Authorization auth = new Authorization();
            auth.setRequestId(request.getId());
            auth.setAuthType(type);
            authorizationMapper.insert(auth);
        }
        if (riskAlert != null) {
            riskService.markHelpRequested(riskAlert, request.getId(), now);
        }
        return requestMap(request);
    }

    /**
     * 模块6：撤回申请改为 withdrawn 状态，保留申请与授权记录用于审计，不再物理删除。
     * 关联风险预警回到“待处理”，患者后续可重新发起求助。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> withdrawRequest(Long userId, Long requestId) {
        Patient patient = requirePatient(userId);
        HelpRequest request = helpRequestMapper.selectById(requestId);
        if (request == null || !request.getPatientId().equals(patient.getId())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "求助申请不存在");
        }
        if (!"pending".equals(request.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(),
                    "申请状态已变化，仅待处理的申请可以撤回，请刷新后重试");
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = helpRequestMapper.update(null, new LambdaUpdateWrapper<HelpRequest>()
                .eq(HelpRequest::getId, requestId)
                .eq(HelpRequest::getStatus, "pending")
                .set(HelpRequest::getStatus, "withdrawn")
                .set(HelpRequest::getWithdrawnAt, now)
                .set(HelpRequest::getUpdatedAt, now));
        if (updated == 0) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(),
                    "申请状态已变化，仅待处理的申请可以撤回，请刷新后重试");
        }
        request.setStatus("withdrawn");
        request.setWithdrawnAt(now);
        request.setUpdatedAt(now);
        riskService.revertHelpRequest(requestId);
        HelpRequest saved = helpRequestMapper.selectById(requestId);
        return requestMap(saved == null ? request : saved);
    }

    /**
     * 模块6：调整可选授权（exercise/discomfort/ai_summary）。
     * 仅待处理/服务中可以调整；撤销写入 revoked_at 保留审计，重新授权复用原行；basic 默认且不可撤销。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateAuthorizations(Long userId, Long requestId, List<String> authTypes) {
        Patient patient = requirePatient(userId);
        HelpRequest request = helpRequestMapper.selectById(requestId);
        if (request == null || !request.getPatientId().equals(patient.getId())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "求助申请不存在");
        }
        if (!"pending".equals(request.getStatus()) && !"serving".equals(request.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "仅待处理或服务中的申请可以调整授权");
        }
        Set<String> requested = new LinkedHashSet<>();
        if (authTypes != null) {
            for (String t : authTypes) {
                if (t == null || t.isBlank() || "basic".equals(t)) {
                    continue;
                }
                if (!AUTH_TYPES.contains(t)) {
                    throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的授权类型：" + t);
                }
                requested.add(t);
            }
        }
        List<Authorization> rows = authRows(requestId);
        Map<String, Authorization> byType = new LinkedHashMap<>();
        for (Authorization row : rows) {
            if (row.getAuthType() != null) {
                byType.putIfAbsent(row.getAuthType(), row);
            }
        }
        LocalDateTime now = LocalDateTime.now();
        if (!byType.containsKey("basic")) {
            Authorization basic = new Authorization();
            basic.setRequestId(requestId);
            basic.setAuthType("basic");
            authorizationMapper.insert(basic);
        }
        for (String type : OPTIONAL_AUTH_TYPES) {
            Authorization existing = byType.get(type);
            boolean selected = requested.contains(type);
            if (selected) {
                if (existing == null) {
                    Authorization auth = new Authorization();
                    auth.setRequestId(requestId);
                    auth.setAuthType(type);
                    authorizationMapper.insert(auth);
                } else if (existing.getRevokedAt() != null) {
                    authorizationMapper.update(null, new LambdaUpdateWrapper<Authorization>()
                            .eq(Authorization::getId, existing.getId())
                            .set(Authorization::getRevokedAt, null));
                }
            } else if (existing != null && existing.getRevokedAt() == null) {
                authorizationMapper.update(null, new LambdaUpdateWrapper<Authorization>()
                        .eq(Authorization::getId, existing.getId())
                        .set(Authorization::getRevokedAt, now));
            }
        }
        List<String> activeTypes = new ArrayList<>();
        activeTypes.add("basic");
        for (String type : OPTIONAL_AUTH_TYPES) {
            if (requested.contains(type)) {
                activeTypes.add(type);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("requestId", requestId);
        result.put("authTypes", activeTypes);
        result.put("authScope", BizConstants.joinAuthScope(activeTypes));
        result.put("authItems", authItemsOf(requestId));
        result.put("authEditable", "pending".equals(request.getStatus()) || "serving".equals(request.getStatus()));
        result.put("authRuleText", AUTH_RULE_TEXT);
        result.put("updatedAt", now);
        return result;
    }

    /**
     * 模块6：求助详情（患者端唯一主入口）。
     * 汇总状态进度、问题描述、康复档案摘要、授权范围、关联风险/记录/总结、指导建议版本与处理结果；
     * 聊天消息由现有聊天接口按 requestId 读取，详情仅提供服务状态与下一步动作。
     */
    public Map<String, Object> requestDetail(Long userId, Long requestId) {
        Patient patient = requirePatient(userId);
        HelpRequest request = helpRequestMapper.selectById(requestId);
        if (request == null || !request.getPatientId().equals(patient.getId())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "求助申请不存在");
        }
        Map<String, Object> detail = new LinkedHashMap<>(requestMap(request));
        Guidance latest = latestGuidanceOf(requestId);
        detail.put("latestGuidance", latest == null ? null : guidanceMap(latest, request));
        detail.put("guidanceVersions", guidanceVersionsOf(requestId, request));
        detail.put("authItems", authItemsOf(requestId));
        detail.put("authEditable", "pending".equals(request.getStatus()) || "serving".equals(request.getStatus()));
        detail.put("authRuleText", AUTH_RULE_TEXT);
        detail.put("availableActions", availableActions(request.getStatus()));
        detail.put("statusHint", statusHint(request.getStatus()));

        RiskAlert alert = linkedRiskAlert(request);
        detail.put("riskAlert", alert == null ? null : riskBrief(alert));
        StageSummary summary = request.getSummaryId() == null ? null : stageSummaryMapper.selectById(request.getSummaryId());
        detail.put("linkedSummary", summary == null || !patient.getId().equals(summary.getPatientId())
                ? null : linkedSummaryBrief(summary));
        detail.put("records", patientRequestRecords(request));
        detail.put("chatAvailable", "serving".equals(request.getStatus()) || "completed".equals(request.getStatus()));
        detail.put("chatReadOnly", "completed".equals(request.getStatus()));
        return detail;
    }

    /** 仅统计当前有效（未撤销）的授权，按固定顺序展示并强制包含不可撤销的 basic */
    private List<String> authTypesOf(Long requestId) {
        Set<String> active = new LinkedHashSet<>();
        active.add("basic");
        for (Authorization row : authRows(requestId)) {
            if (row.getAuthType() != null && row.getRevokedAt() == null) {
                active.add(row.getAuthType());
            }
        }
        List<String> result = new ArrayList<>();
        for (String type : AUTH_ORDER) {
            if (active.contains(type)) {
                result.add(type);
            }
        }
        return result;
    }

    private List<Authorization> authRows(Long requestId) {
        List<Authorization> rows = authorizationMapper.selectList(new LambdaQueryWrapper<Authorization>()
                .eq(Authorization::getRequestId, requestId).orderByAsc(Authorization::getId));
        return rows == null ? new ArrayList<>() : rows;
    }

    private List<Map<String, Object>> authItemsOf(Long requestId) {
        List<Authorization> rows = authRows(requestId);
        Map<String, Authorization> active = new LinkedHashMap<>();
        Map<String, Authorization> latest = new LinkedHashMap<>();
        for (Authorization row : rows) {
            if (row.getAuthType() == null) {
                continue;
            }
            latest.put(row.getAuthType(), row);
            if (row.getRevokedAt() == null) {
                active.put(row.getAuthType(), row);
            }
        }
        List<Map<String, Object>> items = new ArrayList<>();
        for (String type : AUTH_ORDER) {
            boolean basic = "basic".equals(type);
            boolean isActive = basic || active.containsKey(type);
            Authorization last = latest.get(type);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("authType", type);
            item.put("authText", BizConstants.authText(type));
            item.put("active", isActive);
            item.put("revocable", !basic);
            item.put("revokedAt", isActive || last == null ? null : last.getRevokedAt());
            items.add(item);
        }
        return items;
    }

    private Guidance latestGuidanceOf(Long requestId) {
        return guidanceMapper.selectOne(new LambdaQueryWrapper<Guidance>()
                .eq(Guidance::getRequestId, requestId)
                .orderByDesc(Guidance::getVersionNo)
                .orderByDesc(Guidance::getId)
                .last("LIMIT 1"));
    }

    private Map<String, Object> guidanceMap(Guidance g, HelpRequest request) {
        Therapist therapist = therapistMapper.selectById(g.getTherapistId() != null
                ? g.getTherapistId() : request.getTherapistId());
        User tUser = therapist == null ? null : userMapper.selectById(therapist.getUserId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", g.getId());
        m.put("requestId", g.getRequestId());
        m.put("versionNo", g.getVersionNo() == null ? 1 : g.getVersionNo());
        m.put("content", g.getContent());
        m.put("therapistId", g.getTherapistId());
        m.put("therapistName", tUser == null ? "康复师" : tUser.getRealName());
        m.put("therapistTitle", therapist == null || therapist.getTitle() == null ? "" : therapist.getTitle());
        m.put("createdAt", g.getCreatedAt());
        m.put("updatedAt", g.getUpdatedAt() != null ? g.getUpdatedAt() : g.getCreatedAt());
        return m;
    }

    private List<Map<String, Object>> guidanceVersionsOf(Long requestId, HelpRequest request) {
        List<Guidance> rows = guidanceMapper.selectList(new LambdaQueryWrapper<Guidance>()
                .eq(Guidance::getRequestId, requestId)
                .orderByDesc(Guidance::getVersionNo)
                .orderByDesc(Guidance::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        if (rows == null) {
            return result;
        }
        for (Guidance g : rows) {
            result.add(guidanceMap(g, request));
        }
        return result;
    }

    private List<String> availableActions(String status) {
        if ("pending".equals(status)) {
            return List.of("withdraw");
        }
        if ("serving".equals(status)) {
            return List.of("chat", "adjust_auth");
        }
        if ("completed".equals(status)) {
            return List.of("view_result", "re_request");
        }
        if ("rejected".equals(status)) {
            return List.of("choose_other_therapist");
        }
        if ("withdrawn".equals(status)) {
            return List.of("re_request");
        }
        return new ArrayList<>();
    }

    private String statusHint(String status) {
        if ("pending".equals(status)) {
            return "申请已提交，等待康复师受理；受理前可撤回申请或调整授权范围。";
        }
        if ("serving".equals(status)) {
            return "康复师已受理，可在本页在线沟通并查看指导建议；服务中可调整可选授权。";
        }
        if ("completed".equals(status)) {
            return "服务已完成，可查看处理结果与指导建议，聊天记录保留为只读；如需继续咨询可再次求助。";
        }
        if ("rejected".equals(status)) {
            return "申请未通过，可查看拒绝原因并选择其他康复师重新提交。";
        }
        if ("withdrawn".equals(status)) {
            return "申请已撤回（保留记录用于审计），如需继续咨询可重新发起求助。";
        }
        return "";
    }

    private RiskAlert linkedRiskAlert(HelpRequest request) {
        Map<Long, RiskAlert> index = riskService.alertsByHelpRequests(List.of(request.getId()));
        if (index != null) {
            RiskAlert alert = index.get(request.getId());
            if (alert != null) {
                return alert;
            }
        }
        return request.getRiskAlertId() == null ? null
                : riskService.alertById(request.getPatientId(), request.getRiskAlertId());
    }

    private Map<String, Object> riskBrief(RiskAlert alert) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", alert.getId());
        m.put("sourceType", alert.getSourceType());
        m.put("sourceTypeText", BizConstants.riskSourceText(alert.getSourceType()));
        m.put("sourceId", alert.getSourceId());
        m.put("sourceSummary", alert.getSourceSummary());
        m.put("riskLevel", alert.getRiskLevel());
        m.put("riskLevelText", BizConstants.riskLevelText(alert.getRiskLevel()));
        m.put("message", alert.getMessage());
        m.put("suggestion", alert.getSuggestion());
        m.put("status", alert.getStatus());
        m.put("statusText", BizConstants.riskStatusText(alert.getStatus()));
        m.put("createdAt", alert.getCreatedAt());
        return m;
    }

    private Map<String, Object> linkedSummaryBrief(StageSummary s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("periodDays", s.getPeriodDays());
        m.put("periodStart", s.getPeriodStart());
        m.put("periodEnd", s.getPeriodEnd());
        m.put("riskLevel", s.getRiskLevel());
        m.put("riskLevelText", summaryRiskLevelText(s.getRiskLevel()));
        m.put("generatedType", s.getGeneratedType());
        m.put("generatedTypeText", SUMMARY_GENERATED_TYPE.equals(s.getGeneratedType()) ? "规则统计生成" : "旧版总结");
        m.put("status", s.getStatus() == null ? SUMMARY_STATUS_ACTIVE : s.getStatus());
        m.put("recordCount", s.getRecordCount());
        m.put("contentPreview", truncateText(s.getContent(), 300));
        m.put("updatedAt", s.getUpdatedAt());
        m.put("createdAt", s.getCreatedAt());
        return m;
    }

    private Map<String, Object> patientRequestRecords(HelpRequest request) {
        LocalDateTime created = request.getCreatedAt() == null ? LocalDateTime.now() : request.getCreatedAt();
        LocalDateTime from = created.minusDays(30);
        LocalDateTime to = "completed".equals(request.getStatus()) && request.getCompletedAt() != null
                ? request.getCompletedAt() : LocalDateTime.now();
        List<ExerciseRecord> exercises = exerciseRecordMapper.selectList(new LambdaQueryWrapper<ExerciseRecord>()
                .eq(ExerciseRecord::getPatientId, request.getPatientId())
                .ge(ExerciseRecord::getExerciseDate, from.toLocalDate())
                .le(ExerciseRecord::getExerciseDate, to.toLocalDate())
                .le(ExerciseRecord::getCreatedAt, to)
                .orderByDesc(ExerciseRecord::getExerciseDate)
                .orderByDesc(ExerciseRecord::getId));
        List<DiscomfortRecord> discomforts = discomfortRecordMapper.selectList(new LambdaQueryWrapper<DiscomfortRecord>()
                .eq(DiscomfortRecord::getPatientId, request.getPatientId())
                .ge(DiscomfortRecord::getOccurTime, from)
                .le(DiscomfortRecord::getOccurTime, to)
                .le(DiscomfortRecord::getCreatedAt, to)
                .orderByDesc(DiscomfortRecord::getOccurTime)
                .orderByDesc(DiscomfortRecord::getId));
        List<ExerciseRecord> exList = exercises == null ? new ArrayList<>() : exercises;
        List<DiscomfortRecord> disList = discomforts == null ? new ArrayList<>() : discomforts;
        List<Map<String, Object>> exItems = new ArrayList<>();
        for (ExerciseRecord e : exList) {
            if (exItems.size() >= 10) {
                break;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", e.getId());
            item.put("exerciseDate", e.getExerciseDate());
            item.put("exerciseType", rehabRecordSupport.exerciseDisplay(e));
            item.put("duration", e.getDuration());
            item.put("painAfter", e.getPainAfter());
            item.put("completionStatusText", rehabRecordSupport.textOf(RehabRecordSupport.DICT_COMPLETION, e.getCompletionStatus()));
            exItems.add(item);
        }
        List<Map<String, Object>> disItems = new ArrayList<>();
        for (DiscomfortRecord d : disList) {
            if (disItems.size() >= 10) {
                break;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", d.getId());
            item.put("occurTime", d.getOccurTime());
            item.put("bodyPart", rehabRecordSupport.bodyPartDisplay(d));
            item.put("severityText", rehabRecordSupport.textOf(RehabRecordSupport.DICT_SEVERITY, d.getSeverity()));
            item.put("painScore", d.getPainScore());
            item.put("description", d.getDescription());
            disItems.add(item);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("windowStart", from);
        m.put("windowEnd", to);
        m.put("exerciseCount", exList.size());
        m.put("discomfortCount", disList.size());
        m.put("exercises", exItems);
        m.put("discomforts", disItems);
        return m;
    }

    private Map<String, Object> requestMap(HelpRequest r) {
        Therapist therapist = therapistMapper.selectById(r.getTherapistId());
        User tUser = therapist == null ? null : userMapper.selectById(therapist.getUserId());
        List<String> types = authTypesOf(r.getId());
        Guidance guidance = latestGuidanceOf(r.getId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("therapistId", r.getTherapistId());
        m.put("therapistName", tUser == null ? "未知康复师" : tUser.getRealName());
        m.put("therapistTitle", therapist == null ? "" : therapist.getTitle());
        m.put("description", r.getDescription());
        m.put("requestType", r.getRequestType() == null ? "other" : r.getRequestType());
        m.put("requestTypeText", BizConstants.requestTypeText(r.getRequestType() == null ? "other" : r.getRequestType()));
        m.put("urgency", r.getUrgency() == null ? "normal" : r.getUrgency());
        m.put("urgencyText", BizConstants.urgencyText(r.getUrgency() == null ? "normal" : r.getUrgency()));
        m.put("riskAlertId", r.getRiskAlertId());
        m.put("summaryId", r.getSummaryId());
        m.put("status", r.getStatus());
        m.put("statusText", BizConstants.statusText(r.getStatus()));
        m.put("statusHint", statusHint(r.getStatus()));
        m.put("rejectReason", r.getRejectReason());
        m.put("authTypes", types);
        m.put("authScope", BizConstants.joinAuthScope(types));
        m.put("createdAt", r.getCreatedAt());
        m.put("acceptedAt", r.getAcceptedAt());
        m.put("completedAt", r.getCompletedAt());
        m.put("withdrawnAt", r.getWithdrawnAt());
        m.put("guidance", guidance == null ? null : guidance.getContent());
        m.put("guidanceVersion", guidance == null ? null : (guidance.getVersionNo() == null ? 1 : guidance.getVersionNo()));
        m.put("guidanceUpdatedAt", guidance == null ? null
                : (guidance.getUpdatedAt() != null ? guidance.getUpdatedAt() : guidance.getCreatedAt()));
        Patient patient = patientMapper.selectById(r.getPatientId());
        m.put("rehabSummary", rehabProfileSupport.rehabSummary(patient));
        m.put("rehabCompleted", rehabProfileSupport.isCoreComplete(patient));
        return m;
    }

    // ================= 阶段总结 =================

    public List<Map<String, Object>> summaries(Long userId, Integer periodDays) {
        Patient patient = requirePatient(userId);
        return summariesForPatient(patient.getId(), periodDays);
    }

    /** 供康复师在授权后复用同一份结构化阶段总结；调用方必须先校验 ai_summary 授权 */
    public List<Map<String, Object>> summariesForPatient(Long patientId) {
        return summariesForPatient(patientId, null);
    }

    private List<Map<String, Object>> summariesForPatient(Long patientId, Integer periodDays) {
        LambdaQueryWrapper<StageSummary> qw = new LambdaQueryWrapper<StageSummary>()
                .eq(StageSummary::getPatientId, patientId)
                .eq(StageSummary::getStatus, SUMMARY_STATUS_ACTIVE);
        if (periodDays != null) {
            int days = normalizeSummaryPeriodDays(periodDays);
            qw.eq(StageSummary::getPeriodDays, days);
        }
        qw.orderByDesc(StageSummary::getPeriodEnd)
                .orderByDesc(StageSummary::getCreatedAt)
                .orderByDesc(StageSummary::getId);
        List<StageSummary> list = stageSummaryMapper.selectList(qw);
        List<Map<String, Object>> result = new ArrayList<>();
        if (list != null) {
            for (StageSummary s : list) {
                result.add(summaryMap(s));
            }
        }
        return result;
    }

    public Map<String, Object> summaryDetail(Long userId, Long id) {
        Patient patient = requirePatient(userId);
        StageSummary summary = id == null ? null : stageSummaryMapper.selectById(id);
        if (summary == null || !patient.getId().equals(summary.getPatientId())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "阶段总结不存在");
        }
        if (SUMMARY_STATUS_EXPIRED.equals(summary.getStatus())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(),
                    "该阶段总结已过期（同周期有效记录已不足 3 条），请继续记录后重新生成");
        }
        return summaryMap(summary);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> generateSummary(Long userId, Integer periodDays) {
        Patient patient = requirePatient(userId);
        int days = normalizeSummaryPeriodDays(periodDays);
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(days - 1L);

        List<ExerciseRecord> exercises = loadSummaryExercises(patient.getId(), start, end);
        List<DiscomfortRecord> discomforts = loadSummaryDiscomforts(patient.getId(), start, end);
        int recordCount = exercises.size() + discomforts.size();
        if (recordCount < SUMMARY_MIN_RECORDS) {
            return insufficientSummary(patient.getId(), days, start, end,
                    exercises.size(), discomforts.size(), recordCount);
        }

        List<RiskAlert> alerts = loadSummaryAlerts(patient.getId(), exercises, discomforts);
        List<Map<String, Object>> guidances = loadQualifyingGuidances(patient.getId(), start, end);
        Map<String, Object> metrics = computeMetrics(exercises, discomforts, alerts, start, end);
        metrics.put("recordCount", recordCount);

        LocalDate prevEnd = start.minusDays(1);
        LocalDate prevStart = prevEnd.minusDays(days - 1L);
        List<ExerciseRecord> prevExercises = loadSummaryExercises(patient.getId(), prevStart, prevEnd);
        List<DiscomfortRecord> prevDiscomforts = loadSummaryDiscomforts(patient.getId(), prevStart, prevEnd);
        List<RiskAlert> prevAlerts = loadSummaryAlerts(patient.getId(), prevExercises, prevDiscomforts);
        metrics.put("previousPeriod", buildPreviousPeriod(prevExercises, prevDiscomforts, prevAlerts,
                prevStart, prevEnd, metrics));
        metrics.put("guidanceCount", guidances.size());
        metrics.put("guidances", guidances);

        String riskLevel = String.valueOf(metrics.get("highestRiskLevel"));
        String content = truncateSummaryContent(buildSummaryContent(days, start, end, metrics));
        String dataBasis = buildDataBasis(start, end, days, recordCount, exercises.size(), discomforts.size(),
                intVal(metrics, "riskAlertCount"), riskEventCount(metrics), guidances.size(), metrics);
        String metricsJson = writeMetricsJson(metrics);
        LocalDateTime now = LocalDateTime.now();

        StageSummary existing = findSamePeriodSummary(patient.getId(), start, end);
        boolean regenerated = existing != null;
        StageSummary summary = regenerated ? existing : new StageSummary();
        if (!regenerated) {
            summary.setPatientId(patient.getId());
            summary.setPeriodStart(start);
            summary.setPeriodEnd(end);
            summary.setCreatedAt(now);
        }
        summary.setPeriodDays(days);
        summary.setContent(content);
        summary.setDataBasis(dataBasis);
        summary.setRiskLevel(riskLevel);
        summary.setMetricsJson(metricsJson);
        summary.setRecordCount(recordCount);
        summary.setGeneratedType(SUMMARY_GENERATED_TYPE);
        summary.setStatus(SUMMARY_STATUS_ACTIVE);
        summary.setExpiredAt(null);
        summary.setUpdatedAt(now);
        if (regenerated) {
            stageSummaryMapper.updateById(summary);
        } else {
            stageSummaryMapper.insert(summary);
        }

        Map<String, Object> result = summaryMap(summary);
        result.put("generated", true);
        result.put("regenerated", regenerated);
        result.put("updated", regenerated);
        result.put("message", regenerated
                ? "近" + days + "天阶段总结已重新生成，并更新原总结记录"
                : "已根据近" + days + "天记录生成阶段总结");
        return result;
    }

    private List<ExerciseRecord> loadSummaryExercises(Long patientId, LocalDate start, LocalDate end) {
        List<ExerciseRecord> list = exerciseRecordMapper.selectList(new LambdaQueryWrapper<ExerciseRecord>()
                .eq(ExerciseRecord::getPatientId, patientId)
                .ge(ExerciseRecord::getExerciseDate, start)
                .le(ExerciseRecord::getExerciseDate, end)
                .orderByAsc(ExerciseRecord::getExerciseDate)
                .orderByAsc(ExerciseRecord::getId));
        return list == null ? new ArrayList<>() : list;
    }

    private List<DiscomfortRecord> loadSummaryDiscomforts(Long patientId, LocalDate start, LocalDate end) {
        List<DiscomfortRecord> list = discomfortRecordMapper.selectList(new LambdaQueryWrapper<DiscomfortRecord>()
                .eq(DiscomfortRecord::getPatientId, patientId)
                .ge(DiscomfortRecord::getOccurTime, start.atStartOfDay())
                .le(DiscomfortRecord::getOccurTime, end.atTime(23, 59, 59))
                .orderByDesc(DiscomfortRecord::getOccurTime)
                .orderByDesc(DiscomfortRecord::getId));
        return list == null ? new ArrayList<>() : list;
    }

    /**
     * 按来源记录（本周期未删除的运动/不适记录）筛选风险预警，不按预警生成时间截断。
     * 这样补记旧记录、编辑旧记录升风险或预警跨天生成时，记录数与风险事件数口径保持一致。
     */
    private List<RiskAlert> loadSummaryAlerts(Long patientId, List<ExerciseRecord> exercises,
                                              List<DiscomfortRecord> discomforts) {
        Set<Long> exerciseIds = new LinkedHashSet<>();
        if (exercises != null) {
            for (ExerciseRecord e : exercises) {
                if (e != null && e.getId() != null) {
                    exerciseIds.add(e.getId());
                }
            }
        }
        Set<Long> discomfortIds = new LinkedHashSet<>();
        if (discomforts != null) {
            for (DiscomfortRecord d : discomforts) {
                if (d != null && d.getId() != null) {
                    discomfortIds.add(d.getId());
                }
            }
        }
        List<RiskAlert> result = new ArrayList<>();
        List<RiskAlert> all = riskService.alertsByPatient(patientId);
        if (all == null) {
            return result;
        }
        for (RiskAlert alert : all) {
            if (alert == null || alert.getSourceId() == null) {
                continue;
            }
            if (RiskService.SOURCE_EXERCISE.equals(alert.getSourceType())
                    && exerciseIds.contains(alert.getSourceId())) {
                result.add(alert);
            } else if (RiskService.SOURCE_DISCOMFORT.equals(alert.getSourceType())
                    && discomfortIds.contains(alert.getSourceId())) {
                result.add(alert);
            }
        }
        return result;
    }

    private StageSummary findSamePeriodSummary(Long patientId, LocalDate start, LocalDate end) {
        return stageSummaryMapper.selectOne(new LambdaQueryWrapper<StageSummary>()
                .eq(StageSummary::getPatientId, patientId)
                .eq(StageSummary::getPeriodStart, start)
                .eq(StageSummary::getPeriodEnd, end)
                .last("LIMIT 1"));
    }

    private Map<String, Object> insufficientSummary(Long patientId, int days, LocalDate start, LocalDate end,
                                                    int exerciseCount, int discomfortCount, int recordCount) {
        // 数据不足时不生成正式总结；若同周期已有旧总结，则标记过期并从列表/详情/康复师授权查看中隐藏，
        // 避免继续展示包含已删除或过期统计的旧内容。
        StageSummary existing = findSamePeriodSummary(patientId, start, end);
        boolean oldSummaryExpired = existing != null;
        boolean oldSummaryMarkedNow = false;
        if (existing != null && !SUMMARY_STATUS_EXPIRED.equals(existing.getStatus())) {
            LocalDateTime now = LocalDateTime.now();
            existing.setStatus(SUMMARY_STATUS_EXPIRED);
            existing.setExpiredAt(now);
            existing.setUpdatedAt(now);
            stageSummaryMapper.updateById(existing);
            oldSummaryMarkedNow = true;
        }

        int missing = SUMMARY_MIN_RECORDS - recordCount;
        List<String> needRecords = new ArrayList<>();
        needRecords.add("还需继续记录 " + missing + " 条运动或不适记录；运动与不适记录合计至少需要 "
                + SUMMARY_MIN_RECORDS + " 条才生成正式总结。");
        if (exerciseCount == 0) {
            needRecords.add("当前周期还没有运动记录，建议先记录一次运动项目、时长、强度与完成情况。");
        }
        if (discomfortCount == 0) {
            needRecords.add("如出现不适，请及时记录不适部位、症状类型、严重程度、疼痛评分与发生时间。");
        }
        needRecords.add("已删除的记录不计入统计，请确认记录已保存成功后再重新生成。");

        StringBuilder message = new StringBuilder();
        message.append("近").append(days).append("天运动与不适记录合计仅 ").append(recordCount)
                .append(" 条，至少需要 ").append(SUMMARY_MIN_RECORDS)
                .append(" 条才能生成正式阶段总结；请先继续记录 ").append(missing).append(" 条康复记录。");
        if (oldSummaryMarkedNow) {
            message.append("原同周期阶段总结已标记为过期并从列表、详情与康复师授权查看中隐藏，不再展示；继续记录后可重新生成替换原记录。");
            needRecords.add("原同周期阶段总结已标记为过期并隐藏，不再展示已删除记录对应的旧统计。");
        } else if (oldSummaryExpired) {
            message.append("该周期原阶段总结已处于过期状态，不再展示；继续记录后可重新生成替换原记录。");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("generated", false);
        result.put("insufficient", true);
        result.put("periodDays", days);
        result.put("periodStart", start);
        result.put("periodEnd", end);
        result.put("exerciseCount", exerciseCount);
        result.put("discomfortCount", discomfortCount);
        result.put("recordCount", recordCount);
        result.put("requiredCount", SUMMARY_MIN_RECORDS);
        result.put("missingCount", missing);
        result.put("oldSummaryExpired", oldSummaryExpired);
        result.put("oldSummaryMarkedNow", oldSummaryMarkedNow);
        result.put("expiredSummaryId", existing == null ? null : existing.getId());
        result.put("needRecords", needRecords);
        result.put("message", message.toString());
        return result;
    }

    /**
     * 模块6：阶段总结只引用最新一条指导摘要，并携带 requestId 供前端链接到“求助详情”查看完整指导与历史版本，
     * 不再在总结中重复承载完整指导列表。
     */
    private List<Map<String, Object>> loadQualifyingGuidances(Long patientId, LocalDate start, LocalDate end) {
        List<HelpRequest> requests = helpRequestMapper.selectList(new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getPatientId, patientId)
                .in(HelpRequest::getStatus, "serving", "completed")
                .orderByDesc(HelpRequest::getCreatedAt)
                .orderByDesc(HelpRequest::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        if (requests == null) {
            return result;
        }
        for (HelpRequest request : requests) {
            Guidance guidance = guidanceMapper.selectOne(new LambdaQueryWrapper<Guidance>()
                    .eq(Guidance::getRequestId, request.getId())
                    .orderByDesc(Guidance::getVersionNo)
                    .orderByDesc(Guidance::getId)
                    .last("LIMIT 1"));
            if (guidance == null || guidance.getContent() == null || guidance.getContent().isBlank()) {
                continue;
            }
            LocalDateTime when = guidance.getUpdatedAt() != null ? guidance.getUpdatedAt() : guidance.getCreatedAt();
            boolean inPeriod = when != null && !when.toLocalDate().isBefore(start) && !when.toLocalDate().isAfter(end);
            boolean currentActive = "serving".equals(request.getStatus());
            if (!inPeriod && !currentActive) {
                continue;
            }
            Long therapistId = guidance.getTherapistId() != null ? guidance.getTherapistId() : request.getTherapistId();
            Therapist therapist = therapistId == null ? null : therapistMapper.selectById(therapistId);
            User therapistUser = therapist == null ? null : userMapper.selectById(therapist.getUserId());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("guidanceId", guidance.getId());
            item.put("requestId", request.getId());
            item.put("versionNo", guidance.getVersionNo() == null ? 1 : guidance.getVersionNo());
            item.put("requestStatus", request.getStatus());
            item.put("requestStatusText", BizConstants.statusText(request.getStatus()));
            item.put("therapistName", therapistUser == null ? "康复师" : therapistUser.getRealName());
            item.put("therapistTitle", therapist == null || therapist.getTitle() == null ? "" : therapist.getTitle());
            item.put("updatedAt", fmtDateTime(when));
            item.put("inPeriod", inPeriod);
            item.put("currentActive", currentActive);
            item.put("scopeText", inPeriod && currentActive ? "本周期内且当前有效"
                    : (inPeriod ? "本周期内" : "当前有效"));
            item.put("content", guidance.getContent().trim());
            result.add(item);
        }
        result.sort((a, b) -> String.valueOf(b.get("updatedAt")).compareTo(String.valueOf(a.get("updatedAt"))));
        if (result.size() > 1) {
            return new ArrayList<>(result.subList(0, 1));
        }
        return result;
    }

    private Map<String, Object> computeMetrics(List<ExerciseRecord> exercises, List<DiscomfortRecord> discomforts,
                                               List<RiskAlert> alerts, LocalDate start, LocalDate end) {
        Map<String, Object> m = new LinkedHashMap<>();
        int exerciseCount = exercises.size();
        int totalDuration = 0;
        int durationRecordedCount = 0;
        Set<LocalDate> trainingDays = new TreeSet<>();
        int completedCount = 0;
        int partialCount = 0;
        int stoppedCount = 0;
        int completionUnsetCount = 0;
        int painBeforeSum = 0;
        int painBeforeCount = 0;
        int painAfterSum = 0;
        int painAfterCount = 0;
        int painChangeSum = 0;
        int painChangeCount = 0;
        for (ExerciseRecord e : exercises) {
            if (e.getExerciseDate() != null) {
                trainingDays.add(e.getExerciseDate());
            }
            if (e.getDuration() != null) {
                totalDuration += e.getDuration();
                durationRecordedCount++;
            }
            String completionText = rehabRecordSupport.textOf(RehabRecordSupport.DICT_COMPLETION,
                    e.getCompletionStatus());
            if ("已完成".equals(completionText)) {
                completedCount++;
            } else if ("部分完成".equals(completionText)) {
                partialCount++;
            } else if ("中途停止".equals(completionText)) {
                stoppedCount++;
            } else {
                completionUnsetCount++;
            }
            if (e.getPainBefore() != null) {
                painBeforeSum += e.getPainBefore();
                painBeforeCount++;
            }
            if (e.getPainAfter() != null) {
                painAfterSum += e.getPainAfter();
                painAfterCount++;
            }
            if (e.getPainBefore() != null && e.getPainAfter() != null) {
                painChangeSum += e.getPainAfter() - e.getPainBefore();
                painChangeCount++;
            }
        }
        m.put("exerciseCount", exerciseCount);
        m.put("trainingDays", trainingDays.size());
        m.put("totalDuration", totalDuration);
        m.put("durationRecordedCount", durationRecordedCount);
        m.put("avgDuration", durationRecordedCount > 0
                ? round1((double) totalDuration / durationRecordedCount) : null);
        m.put("completedCount", completedCount);
        m.put("partialCount", partialCount);
        m.put("stoppedCount", stoppedCount);
        m.put("completionUnsetCount", completionUnsetCount);
        m.put("completionRate", exerciseCount > 0 ? round1(completedCount * 100.0 / exerciseCount) : null);
        m.put("painBeforeRecordedCount", painBeforeCount);
        m.put("painAfterRecordedCount", painAfterCount);
        m.put("painChangeRecordedCount", painChangeCount);
        m.put("avgPainBefore", painBeforeCount > 0 ? round1((double) painBeforeSum / painBeforeCount) : null);
        m.put("avgPainAfter", painAfterCount > 0 ? round1((double) painAfterSum / painAfterCount) : null);
        m.put("painChange", painChangeCount > 0 ? round1((double) painChangeSum / painChangeCount) : null);

        int mildCount = 0;
        int moderateCount = 0;
        int severeCount = 0;
        int severityUnsetCount = 0;
        Map<String, Integer> rawBodyPartCounts = new LinkedHashMap<>();
        for (DiscomfortRecord d : discomforts) {
            String severityText = rehabRecordSupport.textOf(RehabRecordSupport.DICT_SEVERITY, d.getSeverity());
            if ("轻度".equals(severityText)) {
                mildCount++;
            } else if ("中度".equals(severityText)) {
                moderateCount++;
            } else if ("重度".equals(severityText)) {
                severeCount++;
            } else {
                severityUnsetCount++;
            }
            String part = rehabRecordSupport.bodyPartDisplay(d);
            if (part == null || part.isBlank()) {
                part = "未填写部位";
            }
            rawBodyPartCounts.merge(part, 1, Integer::sum);
        }
        List<Map.Entry<String, Integer>> bodyParts = new ArrayList<>(rawBodyPartCounts.entrySet());
        bodyParts.sort((a, b) -> {
            int c = Integer.compare(b.getValue(), a.getValue());
            return c != 0 ? c : a.getKey().compareTo(b.getKey());
        });
        Map<String, Integer> bodyPartCounts = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : bodyParts) {
            bodyPartCounts.put(entry.getKey(), entry.getValue());
        }
        m.put("discomfortCount", discomforts.size());
        m.put("mildCount", mildCount);
        m.put("moderateCount", moderateCount);
        m.put("severeCount", severeCount);
        m.put("severityUnsetCount", severityUnsetCount);
        m.put("moderateSevereCount", moderateCount + severeCount);
        m.put("bodyPartCounts", bodyPartCounts);
        m.put("topBodyPart", bodyParts.isEmpty() ? null : bodyParts.get(0).getKey());
        m.put("topBodyPartCount", bodyParts.isEmpty() ? 0 : bodyParts.get(0).getValue());

        List<DiscomfortRecord> sortedDiscomforts = new ArrayList<>(discomforts);
        sortedDiscomforts.sort((a, b) -> {
            LocalDateTime ta = a.getOccurTime();
            LocalDateTime tb = b.getOccurTime();
            if (ta == null && tb == null) {
                return Long.compare(idOf(b.getId()), idOf(a.getId()));
            }
            if (ta == null) {
                return 1;
            }
            if (tb == null) {
                return -1;
            }
            int c = tb.compareTo(ta);
            return c != 0 ? c : Long.compare(idOf(b.getId()), idOf(a.getId()));
        });
        if (sortedDiscomforts.isEmpty()) {
            m.put("latestDiscomfort", null);
        } else {
            DiscomfortRecord latest = sortedDiscomforts.get(0);
            Map<String, Object> latestMap = new LinkedHashMap<>();
            latestMap.put("id", latest.getId());
            latestMap.put("occurTime", fmtDateTime(latest.getOccurTime()));
            latestMap.put("bodyPart", rehabRecordSupport.bodyPartDisplay(latest));
            latestMap.put("severity", latest.getSeverity());
            latestMap.put("severityText", rehabRecordSupport.textOf(RehabRecordSupport.DICT_SEVERITY,
                    latest.getSeverity()));
            latestMap.put("painScore", latest.getPainScore());
            latestMap.put("symptomTypeText", rehabRecordSupport.textOf(RehabRecordSupport.DICT_SYMPTOM,
                    latest.getSymptomType()));
            latestMap.put("description", latest.getDescription());
            m.put("latestDiscomfort", latestMap);
        }

        int riskLowCount = 0;
        int riskMediumCount = 0;
        int riskHighCount = 0;
        RiskAlert latestRiskEvent = null;
        for (RiskAlert alert : alerts) {
            if (RiskService.STATUS_CLOSED.equals(alert.getStatus())) {
                continue;
            }
            if ("high".equals(alert.getRiskLevel())) {
                riskHighCount++;
            } else if ("medium".equals(alert.getRiskLevel())) {
                riskMediumCount++;
            } else if ("low".equals(alert.getRiskLevel())) {
                riskLowCount++;
            } else {
                continue;
            }
            if ("high".equals(alert.getRiskLevel()) || "medium".equals(alert.getRiskLevel())) {
                if (latestRiskEvent == null || compareAlertTimeDesc(alert, latestRiskEvent) < 0) {
                    latestRiskEvent = alert;
                }
            }
        }
        int riskEventCount = riskHighCount + riskMediumCount;
        String highestRiskLevel = riskHighCount > 0 ? "high"
                : (riskMediumCount > 0 ? "medium" : (riskLowCount > 0 ? "low" : "none"));
        m.put("riskAlertCount", riskLowCount + riskMediumCount + riskHighCount);
        m.put("riskLowCount", riskLowCount);
        m.put("riskMediumCount", riskMediumCount);
        m.put("riskHighCount", riskHighCount);
        m.put("riskEventCount", riskEventCount);
        m.put("highestRiskLevel", highestRiskLevel);
        m.put("highestRiskLevelText", summaryRiskLevelText(highestRiskLevel));
        if (latestRiskEvent == null) {
            m.put("latestRiskEvent", null);
        } else {
            Map<String, Object> risk = new LinkedHashMap<>();
            risk.put("id", latestRiskEvent.getId());
            risk.put("riskLevel", latestRiskEvent.getRiskLevel());
            risk.put("riskLevelText", BizConstants.riskLevelText(latestRiskEvent.getRiskLevel()));
            risk.put("ruleCode", latestRiskEvent.getRuleCode());
            risk.put("message", latestRiskEvent.getMessage());
            risk.put("suggestion", latestRiskEvent.getSuggestion());
            risk.put("status", latestRiskEvent.getStatus());
            risk.put("statusText", BizConstants.riskStatusText(latestRiskEvent.getStatus()));
            risk.put("sourceType", latestRiskEvent.getSourceType());
            risk.put("sourceTypeText", BizConstants.riskSourceText(latestRiskEvent.getSourceType()));
            risk.put("createdAt", fmtDateTime(latestRiskEvent.getCreatedAt()));
            m.put("latestRiskEvent", risk);
        }
        m.put("trend", buildTrend(exercises, discomforts, start, end));
        return m;
    }

    private List<Map<String, Object>> buildTrend(List<ExerciseRecord> exercises,
                                                 List<DiscomfortRecord> discomforts,
                                                 LocalDate start, LocalDate end) {
        Map<LocalDate, SummaryDay> days = new LinkedHashMap<>();
        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            days.put(cursor, new SummaryDay());
            cursor = cursor.plusDays(1);
        }
        for (ExerciseRecord e : exercises) {
            SummaryDay day = e.getExerciseDate() == null ? null : days.get(e.getExerciseDate());
            if (day == null) {
                continue;
            }
            day.exerciseCount++;
            if (e.getDuration() != null) {
                day.duration += e.getDuration();
            }
            if (e.getPainAfter() != null) {
                day.painAfterSum += e.getPainAfter();
                day.painAfterCount++;
            }
        }
        for (DiscomfortRecord d : discomforts) {
            SummaryDay day = d.getOccurTime() == null ? null : days.get(d.getOccurTime().toLocalDate());
            if (day != null) {
                day.discomfortCount++;
            }
        }
        List<Map<String, Object>> trend = new ArrayList<>();
        for (Map.Entry<LocalDate, SummaryDay> entry : days.entrySet()) {
            SummaryDay day = entry.getValue();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", entry.getKey().toString());
            item.put("exerciseCount", day.exerciseCount);
            item.put("duration", day.duration);
            item.put("discomfortCount", day.discomfortCount);
            item.put("avgPainAfter", day.painAfterCount > 0
                    ? round1((double) day.painAfterSum / day.painAfterCount) : null);
            trend.add(item);
        }
        return trend;
    }

    private Map<String, Object> buildPreviousPeriod(List<ExerciseRecord> exercises,
                                                    List<DiscomfortRecord> discomforts,
                                                    List<RiskAlert> alerts,
                                                    LocalDate prevStart, LocalDate prevEnd,
                                                    Map<String, Object> current) {
        Map<String, Object> full = computeMetrics(exercises, discomforts, alerts, prevStart, prevEnd);
        Map<String, Object> prev = new LinkedHashMap<>();
        prev.put("periodStart", prevStart.toString());
        prev.put("periodEnd", prevEnd.toString());
        boolean hasData = !exercises.isEmpty() || !discomforts.isEmpty();
        prev.put("hasData", hasData);
        if (!hasData) {
            prev.put("message", "上一周期暂无有效康复记录");
            return prev;
        }
        String[] copyKeys = {"exerciseCount", "trainingDays", "totalDuration", "avgDuration",
                "completedCount", "partialCount", "stoppedCount", "completionRate",
                "avgPainBefore", "avgPainAfter", "painChange", "discomfortCount",
                "mildCount", "moderateCount", "severeCount", "moderateSevereCount",
                "riskEventCount", "riskHighCount", "riskMediumCount", "riskLowCount",
                "highestRiskLevel", "highestRiskLevelText"};
        for (String key : copyKeys) {
            prev.put(key, full.get(key));
        }
        Map<String, Object> delta = new LinkedHashMap<>();
        for (String key : new String[]{"exerciseCount", "trainingDays", "totalDuration", "avgDuration",
                "completionRate", "avgPainAfter", "painChange", "discomfortCount",
                "moderateSevereCount", "riskEventCount"}) {
            Object curObj = current.get(key);
            Object prevObj = full.get(key);
            if (curObj instanceof Number && prevObj instanceof Number) {
                delta.put(key, round1(((Number) curObj).doubleValue() - ((Number) prevObj).doubleValue()));
            }
        }
        prev.put("delta", delta);
        return prev;
    }

    private String buildSummaryContent(int days, LocalDate start, LocalDate end, Map<String, Object> m) {
        StringBuilder sb = new StringBuilder();
        int exerciseCount = intVal(m, "exerciseCount");
        int discomfortCount = intVal(m, "discomfortCount");
        int recordCount = exerciseCount + discomfortCount;
        int trainingDays = intVal(m, "trainingDays");

        sb.append("【一、本周期概况】\n");
        sb.append("统计周期：").append(start).append(" 至 ").append(end).append("（近").append(days)
                .append("天），共纳入有效康复记录 ").append(recordCount).append(" 条：运动记录 ")
                .append(exerciseCount).append(" 条、不适记录 ").append(discomfortCount)
                .append(" 条（已排除软删除记录）。");
        if (trainingDays > 0) {
            sb.append("本周期共有 ").append(trainingDays).append(" 天进行了运动训练。");
        }
        sb.append("\n\n");

        sb.append("【二、训练情况】\n");
        if (exerciseCount == 0) {
            sb.append("本周期未记录运动训练。");
        } else {
            sb.append("本周期共运动 ").append(exerciseCount).append(" 次，训练天数 ").append(trainingDays)
                    .append(" 天，累计时长 ").append(intVal(m, "totalDuration")).append(" 分钟");
            Double avgDuration = doubleVal(m, "avgDuration");
            if (avgDuration == null) {
                sb.append("（未填写运动时长，平均时长暂无）");
            } else {
                sb.append("，平均每次 ").append(fmtNumber(avgDuration)).append(" 分钟（按已填时长的 ")
                        .append(intVal(m, "durationRecordedCount")).append(" 条记录计算）");
            }
            sb.append("；完成情况：已完成 ").append(intVal(m, "completedCount")).append(" 次、部分完成 ")
                    .append(intVal(m, "partialCount")).append(" 次、中途停止 ").append(intVal(m, "stoppedCount"))
                    .append(" 次、未填写 ").append(intVal(m, "completionUnsetCount")).append(" 次，完成率 ");
            Double completionRate = doubleVal(m, "completionRate");
            sb.append(completionRate == null ? "暂无" : fmtNumber(completionRate) + "%").append("。");
            Double avgPainAfter = doubleVal(m, "avgPainAfter");
            if (avgPainAfter == null) {
                sb.append("训练后疼痛暂无记录。");
            } else {
                sb.append("平均训练后疼痛 ").append(fmtNumber(avgPainAfter)).append(" 分（已记录 ")
                        .append(intVal(m, "painAfterRecordedCount")).append(" 条）");
                Double painChange = doubleVal(m, "painChange");
                if (painChange == null) {
                    sb.append("；训练前后疼痛变化暂无足够记录。");
                } else {
                    sb.append("；训练前后疼痛平均变化 ").append(fmtSigned(painChange))
                            .append(" 分（正值表示训练后疼痛升高，基于 ")
                            .append(intVal(m, "painChangeRecordedCount")).append(" 条同时填写前后评分的记录）。");
                }
            }
        }
        sb.append("\n\n");

        sb.append("【三、不适与风险】\n");
        if (discomfortCount == 0) {
            sb.append("本周期未记录不适。");
        } else {
            sb.append("本周期共记录不适 ").append(discomfortCount).append(" 次，其中轻度 ")
                    .append(intVal(m, "mildCount")).append(" 次、中度 ").append(intVal(m, "moderateCount"))
                    .append(" 次、重度 ").append(intVal(m, "severeCount")).append(" 次");
            int unset = intVal(m, "severityUnsetCount");
            if (unset > 0) {
                sb.append("、未分级 ").append(unset).append(" 次");
            }
            sb.append("；中重度不适 ").append(intVal(m, "moderateSevereCount")).append(" 次");
            String topBodyPart = strVal(m, "topBodyPart");
            if (topBodyPart != null) {
                sb.append("；高频不适部位：").append(topBodyPart).append("（")
                        .append(intVal(m, "topBodyPartCount")).append(" 次）");
            }
            sb.append("。");
            @SuppressWarnings("unchecked")
            Map<String, Object> latest = (Map<String, Object>) m.get("latestDiscomfort");
            if (latest != null) {
                sb.append("最近一次不适：").append(valueOr(latest.get("occurTime"), "时间未记录")).append("，")
                        .append(valueOr(latest.get("bodyPart"), "部位未记录"));
                String sevText = strVal(latest, "severityText");
                if (sevText != null) {
                    sb.append("，").append(sevText);
                }
                if (latest.get("painScore") instanceof Number) {
                    sb.append("，疼痛评分 ").append(((Number) latest.get("painScore")).intValue()).append("/10");
                }
                String symptom = strVal(latest, "symptomTypeText");
                if (symptom != null) {
                    sb.append("，症状：").append(symptom);
                }
                String desc = strVal(latest, "description");
                if (desc != null) {
                    sb.append("，描述：").append(truncateText(desc, 120));
                }
                sb.append("。");
            }
        }
        sb.append("\n本周期");
        int riskEventCount = intVal(m, "riskEventCount");
        if (riskEventCount == 0) {
            sb.append("未出现中/高风险事件，最高风险等级：").append(summaryRiskLevelText(strVal(m, "highestRiskLevel")))
                    .append("（低风险预警 ").append(intVal(m, "riskLowCount")).append(" 次）");
        } else {
            sb.append("中/高风险事件 ").append(riskEventCount).append(" 次（高风险 ")
                    .append(intVal(m, "riskHighCount")).append(" 次、中风险 ")
                    .append(intVal(m, "riskMediumCount")).append(" 次），最高风险等级：")
                    .append(summaryRiskLevelText(strVal(m, "highestRiskLevel")));
        }
        sb.append("。");
        @SuppressWarnings("unchecked")
        Map<String, Object> latestRisk = (Map<String, Object>) m.get("latestRiskEvent");
        if (latestRisk != null) {
            sb.append("最近一次风险提示（").append(valueOr(latestRisk.get("riskLevelText"), "风险提示"))
                    .append("，").append(valueOr(latestRisk.get("createdAt"), "时间未记录")).append("，")
                    .append(valueOr(latestRisk.get("statusText"), "状态未记录")).append("）：")
                    .append(truncateText(String.valueOf(valueOr(latestRisk.get("message"), "无说明")), 140)).append("。");
        }
        sb.append("风险提示按来源记录日期纳入本周期统计（预警生成时间不影响归属），已关闭预警不计入；由确定性记录规则生成，不构成医学诊断。\n\n");

        sb.append("【四、与上一周期对比】\n");
        appendComparison(sb, m);
        sb.append("\n\n");

        sb.append("【五、康复师建议】\n");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> guidances = m.get("guidances") instanceof List
                ? (List<Map<String, Object>>) m.get("guidances") : new ArrayList<>();
        if (guidances.isEmpty()) {
            sb.append("本周期内暂无康复师指导建议，当前也没有生效中的康复师建议。");
        } else {
            Map<String, Object> g = guidances.get(0);
            sb.append("最新指导摘要：康复师：").append(valueOr(g.get("therapistName"), "康复师"));
            String title = strVal(g, "therapistTitle");
            if (title != null) {
                sb.append("（").append(title).append("）");
            }
            sb.append("，更新时间：").append(valueOr(g.get("updatedAt"), "时间未记录"))
                    .append("，").append(valueOr(g.get("scopeText"), "")).append("：")
                    .append(truncateText(String.valueOf(valueOr(g.get("content"), "")), 260));
            Object requestId = g.get("requestId");
            sb.append("\n完整指导建议与历史版本请前往“我的求助-求助详情”");
            if (requestId != null) {
                sb.append("（申请 #").append(requestId).append("）");
            }
            sb.append("查看。");
        }
        sb.append("\n\n");

        sb.append("【六、下一步注意事项】\n");
        String highest = strVal(m, "highestRiskLevel");
        if ("high".equals(highest)) {
            sb.append("1. 本周期存在高风险提示，建议先暂停相关训练并尽快联系康复师评估；如症状持续、加重或出现明显肿胀、无法负重等情况，请及时就医。\n");
        } else if ("medium".equals(highest)) {
            sb.append("1. 本周期存在中风险提示，建议适当降低训练强度与训练量，观察 24 小时变化，必要时联系康复师。\n");
        } else {
            sb.append("1. 本周期未出现中高风险提示，可继续保持规律记录与循序渐进训练。\n");
        }
        if (intVal(m, "moderateSevereCount") > 0) {
            sb.append("2. 本周期记录到中重度不适 ").append(intVal(m, "moderateSevereCount"))
                    .append(" 次，请优先关注不适部位变化，避免在疼痛明显时强行训练。\n");
        }
        Double painChange = doubleVal(m, "painChange");
        if (painChange != null && painChange > 0) {
            sb.append("3. 训练后疼痛平均较训练前升高 ").append(fmtNumber(painChange))
                    .append(" 分，建议复核训练强度、时长与动作负荷。\n");
        } else if (painChange != null && painChange < 0) {
            sb.append("3. 训练后疼痛平均较训练前下降 ").append(fmtNumber(Math.abs(painChange)))
                    .append(" 分，可继续观察并按康复计划循序推进。\n");
        }
        sb.append("4. 请继续记录运动与不适情况，保持规律作息；阶段总结仅基于系统记录统计，仅供康复参考，不构成医疗诊断或处方。");
        return sb.toString();
    }

    private void appendComparison(StringBuilder sb, Map<String, Object> m) {
        @SuppressWarnings("unchecked")
        Map<String, Object> prev = m.get("previousPeriod") instanceof Map
                ? (Map<String, Object>) m.get("previousPeriod") : null;
        if (prev == null || !Boolean.TRUE.equals(prev.get("hasData"))) {
            String ps = prev == null ? "" : String.valueOf(valueOr(prev.get("periodStart"), ""));
            String pe = prev == null ? "" : String.valueOf(valueOr(prev.get("periodEnd"), ""));
            sb.append("上一周期（").append(ps).append(" 至 ").append(pe).append("）暂无有效康复记录，暂无法对比。");
            return;
        }
        sb.append("上一周期（").append(valueOr(prev.get("periodStart"), "")).append(" 至 ")
                .append(valueOr(prev.get("periodEnd"), "")).append("）共运动 ")
                .append(intVal(prev, "exerciseCount")).append(" 次、记录不适 ")
                .append(intVal(prev, "discomfortCount")).append(" 次。本周期对比：");
        List<String> parts = new ArrayList<>();
        parts.add("运动次数 " + intVal(m, "exerciseCount") + " 次（"
                + deltaText(intVal(m, "exerciseCount") - intVal(prev, "exerciseCount"), "次") + "）");
        parts.add("训练天数 " + intVal(m, "trainingDays") + " 天（"
                + deltaText(intVal(m, "trainingDays") - intVal(prev, "trainingDays"), "天") + "）");
        parts.add("总时长 " + intVal(m, "totalDuration") + " 分钟（"
                + deltaText(intVal(m, "totalDuration") - intVal(prev, "totalDuration"), "分钟") + "）");
        appendOptionalDoubleComparison(parts, "平均每次时长", doubleVal(m, "avgDuration"),
                doubleVal(prev, "avgDuration"), "分钟");
        appendOptionalDoubleComparison(parts, "完成率", doubleVal(m, "completionRate"),
                doubleVal(prev, "completionRate"), "个百分点");
        appendOptionalDoubleComparison(parts, "平均训练后疼痛", doubleVal(m, "avgPainAfter"),
                doubleVal(prev, "avgPainAfter"), "分");
        parts.add("不适次数 " + intVal(m, "discomfortCount") + " 次（"
                + deltaText(intVal(m, "discomfortCount") - intVal(prev, "discomfortCount"), "次") + "）");
        parts.add("中重度不适 " + intVal(m, "moderateSevereCount") + " 次（"
                + deltaText(intVal(m, "moderateSevereCount") - intVal(prev, "moderateSevereCount"), "次") + "）");
        parts.add("风险事件 " + intVal(m, "riskEventCount") + " 次（"
                + deltaText(intVal(m, "riskEventCount") - intVal(prev, "riskEventCount"), "次") + "）");
        parts.add("最高风险等级：" + summaryRiskLevelText(strVal(m, "highestRiskLevel"))
                + "（上一周期：" + summaryRiskLevelText(strVal(prev, "highestRiskLevel")) + "）");
        sb.append(String.join("；", parts)).append("。");
    }

    private void appendOptionalDoubleComparison(List<String> parts, String label, Double cur, Double prev,
                                                String unit) {
        if (cur == null || prev == null) {
            return;
        }
        double delta = round1(cur - prev);
        String change = delta > 0 ? "较上一周期增加 " + fmtNumber(delta) + " " + unit
                : (delta < 0 ? "较上一周期减少 " + fmtNumber(Math.abs(delta)) + " " + unit
                : "与上一周期持平");
        parts.add(label + " " + fmtNumber(cur) + " " + unit + "（" + change + "）");
    }

    private String buildDataBasis(LocalDate start, LocalDate end, int days, int recordCount,
                                  int exerciseCount, int discomfortCount, int riskAlertCount,
                                  int riskEventCount, int guidanceCount, Map<String, Object> metrics) {
        @SuppressWarnings("unchecked")
        Map<String, Object> prev = metrics.get("previousPeriod") instanceof Map
                ? (Map<String, Object>) metrics.get("previousPeriod") : null;
        boolean hasPrev = prev != null && Boolean.TRUE.equals(prev.get("hasData"));
        String basis = "统计周期" + start + "至" + end + "（近" + days + "天）；运动记录" + exerciseCount
                + "条、不适记录" + discomfortCount + "条（合计" + recordCount
                + "条，已排除软删除记录）；未关闭风险预警" + riskAlertCount
                + "条（按来源记录日期归入周期，中/高风险事件" + riskEventCount + "条）；有效康复师建议"
                + guidanceCount + "条；" + (hasPrev ? "上一周期有记录可对比" : "上一周期无记录，暂无对比");
        return truncateText(basis, 1000);
    }

    private String writeMetricsJson(Map<String, Object> metrics) {
        try {
            return JSON.writeValueAsString(metrics);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ResultCode.SERVER_ERROR.getCode(), "阶段总结指标序列化失败");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseMetrics(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            Object parsed = JSON.readValue(json, Object.class);
            return parsed instanceof Map ? (Map<String, Object>) parsed : null;
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, Object> summaryMap(StageSummary s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("patientId", s.getPatientId());
        m.put("periodDays", s.getPeriodDays() == null ? 14 : s.getPeriodDays());
        m.put("periodStart", s.getPeriodStart());
        m.put("periodEnd", s.getPeriodEnd());
        m.put("content", s.getContent());
        m.put("dataBasis", s.getDataBasis());
        m.put("riskLevel", s.getRiskLevel());
        m.put("riskLevelText", s.getRiskLevel() == null ? "暂无风险记录" : summaryRiskLevelText(s.getRiskLevel()));
        m.put("metricsJson", s.getMetricsJson());
        m.put("metrics", parseMetrics(s.getMetricsJson()));
        m.put("recordCount", s.getRecordCount() == null ? 0 : s.getRecordCount());
        m.put("status", s.getStatus() == null ? SUMMARY_STATUS_ACTIVE : s.getStatus());
        m.put("expired", SUMMARY_STATUS_EXPIRED.equals(s.getStatus()));
        m.put("expiredAt", s.getExpiredAt());
        m.put("generatedType", s.getGeneratedType() == null ? "legacy" : s.getGeneratedType());
        m.put("generatedTypeText", SUMMARY_GENERATED_TYPE.equals(s.getGeneratedType())
                ? "规则统计（未使用大模型）" : "旧版总结");
        m.put("createdAt", s.getCreatedAt());
        m.put("updatedAt", s.getUpdatedAt() == null ? s.getCreatedAt() : s.getUpdatedAt());
        return m;
    }

    private int normalizeSummaryPeriodDays(Integer periodDays) {
        int days = periodDays == null ? 14 : periodDays;
        if (!SUMMARY_PERIOD_DAYS.contains(days)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                    "仅支持生成近7天、近14天或近30天阶段总结");
        }
        return days;
    }

    private static String summaryRiskLevelText(String level) {
        if (level == null || level.isBlank() || "none".equals(level)) {
            return "无风险事件";
        }
        return BizConstants.riskLevelText(level);
    }

    private static int riskEventCount(Map<String, Object> metrics) {
        return intVal(metrics, "riskEventCount");
    }

    private static String fmtDateTime(LocalDateTime value) {
        return value == null ? null : value.format(DATETIME_FMT);
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private static String fmtNumber(Double value) {
        if (value == null) {
            return "—";
        }
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private static String fmtSigned(Double value) {
        if (value == null) {
            return "—";
        }
        String text = fmtNumber(value);
        return value > 0 ? "+" + text : text;
    }

    private static String deltaText(int delta, String unit) {
        if (delta > 0) {
            return "较上一周期增加 " + delta + " " + unit;
        }
        if (delta < 0) {
            return "较上一周期减少 " + Math.abs(delta) + " " + unit;
        }
        return "与上一周期持平";
    }

    private static String truncateText(String text, int max) {
        if (text == null) {
            return "";
        }
        String v = text.trim();
        if (v.length() <= max) {
            return v;
        }
        return v.substring(0, Math.max(0, max - 1)) + "…";
    }

    private String truncateSummaryContent(String content) {
        if (content.length() <= SUMMARY_CONTENT_MAX) {
            return content;
        }
        return content.substring(0, SUMMARY_CONTENT_MAX - 1) + "…";
    }

    private static Object valueOr(Object value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? fallback : text;
    }

    private static int intVal(Map<String, Object> map, String key) {
        Object v = map == null ? null : map.get(key);
        return v instanceof Number ? ((Number) v).intValue() : 0;
    }

    private static Double doubleVal(Map<String, Object> map, String key) {
        Object v = map == null ? null : map.get(key);
        return v instanceof Number ? ((Number) v).doubleValue() : null;
    }

    private static String strVal(Map<String, Object> map, String key) {
        Object v = map == null ? null : map.get(key);
        if (v == null) {
            return null;
        }
        String text = String.valueOf(v).trim();
        return text.isEmpty() ? null : text;
    }

    private static long idOf(Long id) {
        return id == null ? 0L : id;
    }

    private static int compareAlertTimeDesc(RiskAlert a, RiskAlert b) {
        LocalDateTime ta = a.getCreatedAt();
        LocalDateTime tb = b.getCreatedAt();
        if (ta == null && tb == null) {
            return Long.compare(idOf(b.getId()), idOf(a.getId()));
        }
        if (ta == null) {
            return 1;
        }
        if (tb == null) {
            return -1;
        }
        int c = tb.compareTo(ta);
        return c != 0 ? c : Long.compare(idOf(b.getId()), idOf(a.getId()));
    }

    private static class SummaryDay {
        private int exerciseCount;
        private int duration;
        private int discomfortCount;
        private int painAfterSum;
        private int painAfterCount;
    }

    public List<Map<String, Object>> guidances(Long userId) {
        Patient patient = requirePatient(userId);
        List<HelpRequest> requests = helpRequestMapper.selectList(new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getPatientId, patient.getId())
                .in(HelpRequest::getStatus, "serving", "completed")
                .orderByDesc(HelpRequest::getCreatedAt)
                .orderByDesc(HelpRequest::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (HelpRequest r : requests) {
            Guidance g = guidanceMapper.selectOne(new LambdaQueryWrapper<Guidance>()
                    .eq(Guidance::getRequestId, r.getId())
                    .orderByDesc(Guidance::getVersionNo)
                    .orderByDesc(Guidance::getId)
                    .last("LIMIT 1"));
            if (g == null) {
                continue;
            }
            Therapist therapist = therapistMapper.selectById(r.getTherapistId());
            User tUser = therapist == null ? null : userMapper.selectById(therapist.getUserId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", g.getId());
            m.put("requestId", r.getId());
            m.put("versionNo", g.getVersionNo() == null ? 1 : g.getVersionNo());
            m.put("therapistName", tUser == null ? "康复师" : tUser.getRealName());
            m.put("therapistTitle", therapist == null ? "" : therapist.getTitle());
            m.put("content", g.getContent());
            m.put("updatedAt", g.getUpdatedAt() != null ? g.getUpdatedAt() : g.getCreatedAt());
            m.put("requestStatusText", BizConstants.statusText(r.getStatus()));
            result.add(m);
        }
        return result;
    }

    // [冗余清理 2026-12-22] 以下私有方法经全量引用核查未被调用，注释保留以便回滚；确认无用后可删除。
    // private Guidance latestGuidance(Long patientId) {
    // List<HelpRequest> requests = helpRequestMapper.selectList(new LambdaQueryWrapper<HelpRequest>()
    // .eq(HelpRequest::getPatientId, patientId)
    // .ne(HelpRequest::getStatus, "rejected"));
    // Guidance latest = null;
    // for (HelpRequest r : requests) {
    // Guidance g = guidanceMapper.selectOne(new LambdaQueryWrapper<Guidance>()
    // .eq(Guidance::getRequestId, r.getId()).last("LIMIT 1"));
    // if (g != null && (latest == null || (g.getUpdatedAt() != null && latest.getUpdatedAt() != null
    // && g.getUpdatedAt().isAfter(latest.getUpdatedAt())))) {
    // latest = g;
    // }
    // }
    // return latest;
    // }

    // ================= 知识库（模块7：内容与元数据，非AI问答） =================
    // 患者端只返回 enabled=1 且 process_status='success' 且正文非空的知识；
    // 响应字段采用白名单，不暴露处理状态、失败原因等内部字段。

    public List<Map<String, Object>> knowledgeList(Long userId, String keyword, String bodyPart,
                                                   String rehabStage, String category, Boolean recommendedOnly) {
        Patient patient = requirePatient(userId);
        return knowledgeList(patient, keyword, bodyPart, rehabStage, category, recommendedOnly);
    }

    private List<Map<String, Object>> knowledgeList(Patient patient, String keyword, String bodyPart,
                                                    String rehabStage, String category, Boolean recommendedOnly) {
        List<KnowledgeDoc> docs = knowledgeDocMapper.selectList(new LambdaQueryWrapper<KnowledgeDoc>()
                .eq(KnowledgeDoc::getEnabled, 1)
                .eq(KnowledgeDoc::getProcessStatus, KnowledgeSupport.STATUS_SUCCESS)
                .orderByDesc(KnowledgeDoc::getUpdatedAt)
                .orderByDesc(KnowledgeDoc::getId));
        List<KnowledgeView> views = new ArrayList<>();
        if (docs == null) {
            return new ArrayList<>();
        }
        String cat = normalizeKnowledgeFilter(category);
        String part = normalizeKnowledgeFilter(bodyPart);
        String stage = normalizeKnowledgeFilter(rehabStage);
        boolean onlyRecommended = Boolean.TRUE.equals(recommendedOnly);
        for (KnowledgeDoc d : docs) {
            if (!KnowledgeSupport.isReadable(d)) {
                continue;
            }
            if (cat != null && !cat.equals(d.getCategory())) {
                continue;
            }
            if (part != null && !part.equals(d.getBodyPart())) {
                continue;
            }
            if (stage != null && !stage.equals(d.getRehabStage())) {
                continue;
            }
            if (!KnowledgeSupport.matchesKeyword(d, keyword)) {
                continue;
            }
            KnowledgeSupport.Recommendation rec = recommendFor(d, patient);
            if (onlyRecommended && !rec.recommended()) {
                continue;
            }
            views.add(new KnowledgeView(d, rec));
        }
        views.sort((a, b) -> {
            int c = Integer.compare(b.rec().score(), a.rec().score());
            if (c != 0) {
                return c;
            }
            LocalDateTime ta = a.doc().getUpdatedAt();
            LocalDateTime tb = b.doc().getUpdatedAt();
            if (ta != null && tb != null) {
                c = tb.compareTo(ta);
                if (c != 0) {
                    return c;
                }
            } else if (ta != null) {
                return -1;
            } else if (tb != null) {
                return 1;
            }
            Long ia = a.doc().getId();
            Long ib = b.doc().getId();
            if (ia != null && ib != null) {
                return Long.compare(ib, ia);
            }
            return 0;
        });
        List<Map<String, Object>> result = new ArrayList<>();
        for (KnowledgeView v : views) {
            result.add(knowledgeMap(v.doc(), v.rec(), false));
        }
        return result;
    }

    public Map<String, Object> knowledgeDetail(Long userId, Long id) {
        Patient patient = requirePatient(userId);
        KnowledgeDoc doc = knowledgeDocMapper.selectById(id);
        if (!KnowledgeSupport.isReadable(doc)) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "知识文档不存在或已下架");
        }
        return knowledgeMap(doc, recommendFor(doc, patient), true);
    }

    public Map<String, Object> knowledgeFilters() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("categories", categories());
        m.put("bodyPartOptions", rehabProfileSupport.optionList(RehabProfileSupport.DICT_INJURY_PART));
        m.put("rehabStageOptions", rehabProfileSupport.optionList(RehabProfileSupport.DICT_REHAB_STAGE));
        return m;
    }

    private KnowledgeSupport.Recommendation recommendFor(KnowledgeDoc doc, Patient patient) {
        String injuryPart = patient == null ? null : patient.getInjuryPart();
        String injuryType = patient == null ? null : patient.getInjuryType();
        String rehabStage = patient == null ? null : patient.getRehabStage();
        String partName = rehabProfileSupport.dictName(RehabProfileSupport.DICT_INJURY_PART, injuryPart);
        String stageName = rehabProfileSupport.dictName(RehabProfileSupport.DICT_REHAB_STAGE, rehabStage);
        return KnowledgeSupport.recommend(doc, injuryPart, partName, injuryType, rehabStage, stageName);
    }

    private Map<String, Object> knowledgeMap(KnowledgeDoc d, KnowledgeSupport.Recommendation rec, boolean detail) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("title", d.getTitle());
        m.put("category", d.getCategory());
        m.put("description", d.getDescription());
        m.put("bodyPart", d.getBodyPart());
        m.put("bodyPartText", rehabProfileSupport.dictName(RehabProfileSupport.DICT_INJURY_PART, d.getBodyPart()));
        m.put("injuryType", d.getInjuryType());
        m.put("rehabStage", d.getRehabStage());
        m.put("rehabStageText", rehabProfileSupport.dictName(RehabProfileSupport.DICT_REHAB_STAGE, d.getRehabStage()));
        m.put("tags", KnowledgeSupport.splitTags(d.getTags()));
        m.put("source", d.getSource());
        m.put("contraindications", d.getContraindications());
        if (detail) {
            m.put("content", d.getContent());
        }
        m.put("updatedAt", d.getUpdatedAt());
        m.put("recommended", rec.recommended());
        m.put("recommendScore", rec.score());
        m.put("recommendReasons", rec.reasons());
        m.put("recommendLabel", rec.label());
        m.put("recommendReason", rec.reasonText());
        return m;
    }

    private static String normalizeKnowledgeFilter(String value) {
        String v = KnowledgeSupport.trimToNull(value);
        if (v == null || "全部".equals(v) || "all".equalsIgnoreCase(v)) {
            return null;
        }
        return v;
    }

    private record KnowledgeView(KnowledgeDoc doc, KnowledgeSupport.Recommendation rec) {
    }

    public List<String> categories() {
        return dictMapper.selectList(new LambdaQueryWrapper<Dict>()
                        .eq(Dict::getDictType, "knowledge_category")
                        .eq(Dict::getEnabled, 1)
                        .orderByAsc(Dict::getSort)).stream()
                .map(Dict::getDictName).collect(Collectors.toList());
    }

    public List<String> specialties() {
        return dictMapper.selectList(new LambdaQueryWrapper<Dict>()
                        .eq(Dict::getDictType, "specialty")
                        .eq(Dict::getEnabled, 1)
                        .orderByAsc(Dict::getSort)).stream()
                .map(Dict::getDictName).collect(Collectors.toList());
    }

    // ================= 工具方法 =================

    private LocalDate parseDate(String value, String message) {
        try {
            return LocalDate.parse(value.trim(), DATE_FMT);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), message);
        }
    }

    private LocalDate parseOptionalDate(String value, String formatMessage, String futureMessage, LocalDate today) {
        String v = trimToNull(value);
        if (v == null) {
            return null;
        }
        LocalDate date = parseDate(v, formatMessage);
        if (date.isAfter(today)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), futureMessage);
        }
        return date;
    }

    private String limitOptional(String value, int maxLength, String label) {
        String v = trimToNull(value);
        if (v != null && v.length() > maxLength) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), label + "不能超过" + maxLength + "字");
        }
        return v;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }

    // [冗余清理 2026-12-22] 以下私有方法经全量引用核查未被调用，注释保留以便回滚；确认无用后可删除。
    // private LocalDateTime parseDateTime(String value) {
    // if (value == null) {
    // throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "时间不能为空");
    // }
    // String v = value.trim();
    // try {
    // if (v.contains("T")) {
    // return LocalDateTime.parse(v);
    // }
    // return LocalDateTime.parse(v, DATETIME_FMT);
    // } catch (DateTimeParseException e) {
    // throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "时间格式应为yyyy-MM-dd HH:mm:ss");
    // }
    // }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
