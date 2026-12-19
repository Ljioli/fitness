package com.fitness.modules.patient.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.common.BizConstants;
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
import com.fitness.modules.patient.dto.DiscomfortRequest;
import com.fitness.modules.patient.dto.ExerciseRequest;
import com.fitness.modules.patient.dto.ProfileUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final Set<String> AUTH_TYPES = Set.of("basic", "exercise", "discomfort");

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
                .in(HelpRequest::getStatus, "serving", "accepted"));
        long summaryCount = stageSummaryMapper.selectCount(new LambdaQueryWrapper<StageSummary>()
                .eq(StageSummary::getPatientId, patient.getId()));

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("records", exCount + disCount);
        stats.put("requests", reqCount);
        stats.put("serving", servingCount);
        stats.put("summaries", summaryCount);

        List<Map<String, Object>> therapists = therapists(null, null);
        List<Map<String, Object>> knowledge = knowledgeList(null, null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stats", stats);
        result.put("therapists", therapists.size() > 3 ? therapists.subList(0, 3) : therapists);
        result.put("knowledge", knowledge.size() > 3 ? knowledge.subList(0, 3) : knowledge);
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
        Patient patient = requirePatient(userId);
        List<HelpRequest> list = helpRequestMapper.selectList(new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getPatientId, patient.getId())
                .orderByDesc(HelpRequest::getCreatedAt)
                .orderByDesc(HelpRequest::getId));
        List<Map<String, Object>> result = new ArrayList<>();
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
                .in(HelpRequest::getStatus, "pending", "serving", "accepted"));
        if (active != null && active > 0) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "您与该康复师已有进行中的求助申请，请勿重复提交");
        }

        HelpRequest request = new HelpRequest();
        request.setPatientId(patient.getId());
        request.setTherapistId(therapist.getId());
        request.setDescription(desc);
        request.setStatus("pending");
        helpRequestMapper.insert(request);
        for (String type : types) {
            Authorization auth = new Authorization();
            auth.setRequestId(request.getId());
            auth.setAuthType(type);
            authorizationMapper.insert(auth);
        }
        return requestMap(request);
    }

    @Transactional(rollbackFor = Exception.class)
    public void withdrawRequest(Long userId, Long requestId) {
        Patient patient = requirePatient(userId);
        HelpRequest request = helpRequestMapper.selectById(requestId);
        if (request == null || !request.getPatientId().equals(patient.getId())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "申请不存在");
        }
        if (!"pending".equals(request.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "仅待处理的申请可以撤回");
        }
        authorizationMapper.delete(new LambdaQueryWrapper<Authorization>().eq(Authorization::getRequestId, requestId));
        helpRequestMapper.deleteById(requestId);
    }

    private List<String> authTypesOf(Long requestId) {
        return authorizationMapper.selectList(new LambdaQueryWrapper<Authorization>()
                        .eq(Authorization::getRequestId, requestId)).stream()
                .map(Authorization::getAuthType).collect(Collectors.toList());
    }

    private Map<String, Object> requestMap(HelpRequest r) {
        Therapist therapist = therapistMapper.selectById(r.getTherapistId());
        User tUser = therapist == null ? null : userMapper.selectById(therapist.getUserId());
        List<String> types = authTypesOf(r.getId());
        Guidance guidance = guidanceMapper.selectOne(new LambdaQueryWrapper<Guidance>()
                .eq(Guidance::getRequestId, r.getId()).last("LIMIT 1"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("therapistId", r.getTherapistId());
        m.put("therapistName", tUser == null ? "未知康复师" : tUser.getRealName());
        m.put("therapistTitle", therapist == null ? "" : therapist.getTitle());
        m.put("description", r.getDescription());
        m.put("status", r.getStatus());
        m.put("statusText", BizConstants.statusText(r.getStatus()));
        m.put("rejectReason", r.getRejectReason());
        m.put("authTypes", types);
        m.put("authScope", BizConstants.joinAuthScope(types));
        m.put("createdAt", r.getCreatedAt());
        m.put("acceptedAt", r.getAcceptedAt());
        m.put("completedAt", r.getCompletedAt());
        m.put("guidance", guidance == null ? null : guidance.getContent());
        m.put("guidanceUpdatedAt", guidance == null ? null : guidance.getUpdatedAt());
        return m;
    }

    // ================= 康复记录 =================

    public Map<String, Object> records(Long userId) {
        Patient patient = requirePatient(userId);
        List<ExerciseRecord> exercises = exerciseRecordMapper.selectList(new LambdaQueryWrapper<ExerciseRecord>()
                .eq(ExerciseRecord::getPatientId, patient.getId())
                .orderByDesc(ExerciseRecord::getExerciseDate)
                .orderByDesc(ExerciseRecord::getId));
        List<DiscomfortRecord> discomforts = discomfortRecordMapper.selectList(new LambdaQueryWrapper<DiscomfortRecord>()
                .eq(DiscomfortRecord::getPatientId, patient.getId())
                .orderByDesc(DiscomfortRecord::getOccurTime)
                .orderByDesc(DiscomfortRecord::getId));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("exercise", exercises.stream().map(this::exerciseMap).collect(Collectors.toList()));
        m.put("discomfort", discomforts.stream().map(this::discomfortMap).collect(Collectors.toList()));
        return m;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addExercise(Long userId, ExerciseRequest req) {
        Patient patient = requirePatient(userId);
        LocalDate date = parseDate(req.getExerciseDate(), "运动日期格式应为yyyy-MM-dd");
        if (date.isAfter(LocalDate.now())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "运动日期不能晚于今天");
        }
        ExerciseRecord record = new ExerciseRecord();
        record.setPatientId(patient.getId());
        record.setExerciseType(req.getExerciseType().trim());
        record.setExerciseDate(date);
        record.setDuration(req.getDuration());
        record.setIntensity(req.getIntensity());
        record.setRemark(req.getRemark());
        exerciseRecordMapper.insert(record);
        return exerciseMap(exerciseRecordMapper.selectById(record.getId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addDiscomfort(Long userId, DiscomfortRequest req) {
        Patient patient = requirePatient(userId);
        LocalDateTime time = parseDateTime(req.getOccurTime());
        if (time.isAfter(LocalDateTime.now().plusMinutes(1))) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "发生时间不能晚于当前时间");
        }
        DiscomfortRecord record = new DiscomfortRecord();
        record.setPatientId(patient.getId());
        record.setBodyPart(req.getBodyPart().trim());
        record.setDescription(req.getDescription());
        record.setOccurTime(time);
        record.setSeverity(req.getSeverity());
        record.setSource("manual");
        record.setRemark(req.getRemark());
        discomfortRecordMapper.insert(record);
        return discomfortMap(discomfortRecordMapper.selectById(record.getId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteExercise(Long userId, Long id) {
        Patient patient = requirePatient(userId);
        ExerciseRecord record = exerciseRecordMapper.selectById(id);
        if (record == null || !record.getPatientId().equals(patient.getId())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "记录不存在");
        }
        exerciseRecordMapper.deleteById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteDiscomfort(Long userId, Long id) {
        Patient patient = requirePatient(userId);
        DiscomfortRecord record = discomfortRecordMapper.selectById(id);
        if (record == null || !record.getPatientId().equals(patient.getId())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "记录不存在");
        }
        discomfortRecordMapper.deleteById(id);
    }

    private Map<String, Object> exerciseMap(ExerciseRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("type", "exercise");
        m.put("exerciseType", r.getExerciseType());
        m.put("exerciseDate", r.getExerciseDate());
        m.put("duration", r.getDuration());
        m.put("intensity", r.getIntensity());
        m.put("remark", r.getRemark());
        m.put("createdAt", r.getCreatedAt());
        return m;
    }

    private Map<String, Object> discomfortMap(DiscomfortRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("type", "discomfort");
        m.put("bodyPart", r.getBodyPart());
        m.put("description", r.getDescription());
        m.put("occurTime", r.getOccurTime());
        m.put("severity", r.getSeverity());
        m.put("source", r.getSource());
        m.put("remark", r.getRemark());
        m.put("createdAt", r.getCreatedAt());
        return m;
    }

    // ================= 阶段总结 =================

    public List<Map<String, Object>> summaries(Long userId) {
        Patient patient = requirePatient(userId);
        List<StageSummary> list = stageSummaryMapper.selectList(new LambdaQueryWrapper<StageSummary>()
                .eq(StageSummary::getPatientId, patient.getId())
                .orderByDesc(StageSummary::getCreatedAt)
                .orderByDesc(StageSummary::getId));
        return list.stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("periodStart", s.getPeriodStart());
            m.put("periodEnd", s.getPeriodEnd());
            m.put("content", s.getContent());
            m.put("dataBasis", s.getDataBasis());
            m.put("createdAt", s.getCreatedAt());
            return m;
        }).collect(Collectors.toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> generateSummary(Long userId) {
        Patient patient = requirePatient(userId);
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(13);
        List<ExerciseRecord> exercises = exerciseRecordMapper.selectList(new LambdaQueryWrapper<ExerciseRecord>()
                .eq(ExerciseRecord::getPatientId, patient.getId())
                .ge(ExerciseRecord::getExerciseDate, start)
                .le(ExerciseRecord::getExerciseDate, end));
        List<DiscomfortRecord> discomforts = discomfortRecordMapper.selectList(new LambdaQueryWrapper<DiscomfortRecord>()
                .eq(DiscomfortRecord::getPatientId, patient.getId())
                .ge(DiscomfortRecord::getOccurTime, start.atStartOfDay())
                .le(DiscomfortRecord::getOccurTime, end.atTime(23, 59, 59)));

        int totalMinutes = exercises.stream().mapToInt(e -> e.getDuration() == null ? 0 : e.getDuration()).sum();
        int avgMinutes = exercises.isEmpty() ? 0 : Math.round((float) totalMinutes / exercises.size());
        long mild = discomforts.stream().filter(d -> "轻度".equals(d.getSeverity()) || "mild".equals(d.getSeverity())).count();
        long moderate = discomforts.stream().filter(d -> "中度".equals(d.getSeverity()) || "moderate".equals(d.getSeverity())).count();
        long severe = discomforts.stream().filter(d -> "重度".equals(d.getSeverity()) || "severe".equals(d.getSeverity())).count();

        StringBuilder sb = new StringBuilder();
        sb.append("【康复阶段总结】\n统计周期：").append(start).append(" 至 ").append(end).append("\n");
        sb.append("本周期共记录运动 ").append(exercises.size()).append(" 次，累计 ").append(totalMinutes)
                .append(" 分钟，平均每次 ").append(avgMinutes).append(" 分钟；记录不适 ").append(discomforts.size())
                .append(" 次（轻度 ").append(mild).append(" 次、中度 ").append(moderate).append(" 次、重度 ").append(severe).append(" 次）。\n");
        if (!discomforts.isEmpty()) {
            DiscomfortRecord latest = discomforts.get(0);
            sb.append("最近一次不适记录：").append(latest.getBodyPart());
            if (latest.getDescription() != null && !latest.getDescription().isBlank()) {
                sb.append(" — ").append(latest.getDescription());
            }
            if (latest.getSeverity() != null) {
                sb.append("（").append(latest.getSeverity()).append("）");
            }
            sb.append("\n");
        }
        Guidance guidance = latestGuidance(patient.getId());
        if (guidance != null && guidance.getContent() != null) {
            sb.append("康复师指导建议：").append(guidance.getContent()).append("\n");
        }
        sb.append("建议：保持规律记录与适度训练；如不适持续或加重，请及时联系康复师或就医。");

        StageSummary summary = new StageSummary();
        summary.setPatientId(patient.getId());
        summary.setPeriodStart(start);
        summary.setPeriodEnd(end);
        summary.setContent(sb.toString());
        summary.setDataBasis("运动记录" + exercises.size() + "条，不适记录" + discomforts.size() + "条"
                + (guidance == null ? "" : "，康复师指导建议1条"));
        stageSummaryMapper.insert(summary);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", summary.getId());
        m.put("periodStart", summary.getPeriodStart());
        m.put("periodEnd", summary.getPeriodEnd());
        m.put("content", summary.getContent());
        m.put("dataBasis", summary.getDataBasis());
        m.put("createdAt", summary.getCreatedAt());
        return m;
    }

    public List<Map<String, Object>> guidances(Long userId) {
        Patient patient = requirePatient(userId);
        List<HelpRequest> requests = helpRequestMapper.selectList(new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getPatientId, patient.getId())
                .ne(HelpRequest::getStatus, "rejected")
                .orderByDesc(HelpRequest::getCreatedAt));
        List<Map<String, Object>> result = new ArrayList<>();
        for (HelpRequest r : requests) {
            Guidance g = guidanceMapper.selectOne(new LambdaQueryWrapper<Guidance>()
                    .eq(Guidance::getRequestId, r.getId()).last("LIMIT 1"));
            if (g == null) {
                continue;
            }
            Therapist therapist = therapistMapper.selectById(r.getTherapistId());
            User tUser = therapist == null ? null : userMapper.selectById(therapist.getUserId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", g.getId());
            m.put("requestId", r.getId());
            m.put("therapistName", tUser == null ? "康复师" : tUser.getRealName());
            m.put("therapistTitle", therapist == null ? "" : therapist.getTitle());
            m.put("content", g.getContent());
            m.put("updatedAt", g.getUpdatedAt());
            m.put("requestStatusText", BizConstants.statusText(r.getStatus()));
            result.add(m);
        }
        return result;
    }

    private Guidance latestGuidance(Long patientId) {
        List<HelpRequest> requests = helpRequestMapper.selectList(new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getPatientId, patientId)
                .ne(HelpRequest::getStatus, "rejected"));
        Guidance latest = null;
        for (HelpRequest r : requests) {
            Guidance g = guidanceMapper.selectOne(new LambdaQueryWrapper<Guidance>()
                    .eq(Guidance::getRequestId, r.getId()).last("LIMIT 1"));
            if (g != null && (latest == null || (g.getUpdatedAt() != null && latest.getUpdatedAt() != null
                    && g.getUpdatedAt().isAfter(latest.getUpdatedAt())))) {
                latest = g;
            }
        }
        return latest;
    }

    // ================= 知识库（非AI问答） =================

    public List<Map<String, Object>> knowledgeList(String keyword, String category) {
        List<KnowledgeDoc> docs = knowledgeDocMapper.selectList(new LambdaQueryWrapper<KnowledgeDoc>()
                .eq(KnowledgeDoc::getEnabled, 1)
                .orderByDesc(KnowledgeDoc::getUpdatedAt)
                .orderByDesc(KnowledgeDoc::getId));
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Map<String, Object>> result = new ArrayList<>();
        for (KnowledgeDoc d : docs) {
            if (category != null && !category.isBlank() && !category.equals(d.getCategory())) {
                continue;
            }
            if (!kw.isEmpty()) {
                String haystack = (nullToEmpty(d.getTitle()) + " " + nullToEmpty(d.getDescription())).toLowerCase();
                if (!haystack.contains(kw)) {
                    continue;
                }
            }
            result.add(knowledgeMap(d));
        }
        return result;
    }

    public Map<String, Object> knowledgeDetail(Long id) {
        KnowledgeDoc doc = knowledgeDocMapper.selectById(id);
        if (doc == null || doc.getEnabled() == null || doc.getEnabled() != 1) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "知识文档不存在或已下架");
        }
        return knowledgeMap(doc);
    }

    private Map<String, Object> knowledgeMap(KnowledgeDoc d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("title", d.getTitle());
        m.put("category", d.getCategory());
        m.put("description", d.getDescription());
        m.put("processStatus", d.getProcessStatus());
        m.put("updatedAt", d.getUpdatedAt());
        return m;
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

    private LocalDateTime parseDateTime(String value) {
        if (value == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "时间不能为空");
        }
        String v = value.trim();
        try {
            if (v.contains("T")) {
                return LocalDateTime.parse(v);
            }
            return LocalDateTime.parse(v, DATETIME_FMT);
        } catch (DateTimeParseException e) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "时间格式应为yyyy-MM-dd HH:mm:ss");
        }
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
