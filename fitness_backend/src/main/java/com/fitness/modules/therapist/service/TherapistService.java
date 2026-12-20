package com.fitness.modules.therapist.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fitness.common.BizConstants;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.Authorization;
import com.fitness.entity.ChatSession;
import com.fitness.entity.DiscomfortRecord;
import com.fitness.entity.Dict;
import com.fitness.entity.ExerciseRecord;
import com.fitness.entity.Guidance;
import com.fitness.entity.HelpRequest;
import com.fitness.entity.Patient;
import com.fitness.entity.Therapist;
import com.fitness.entity.User;
import com.fitness.mapper.AuthorizationMapper;
import com.fitness.mapper.ChatSessionMapper;
import com.fitness.mapper.DictMapper;
import com.fitness.mapper.DiscomfortRecordMapper;
import com.fitness.mapper.ExerciseRecordMapper;
import com.fitness.mapper.GuidanceMapper;
import com.fitness.mapper.HelpRequestMapper;
import com.fitness.mapper.PatientMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.modules.patient.service.RehabProfileSupport;
import com.fitness.modules.patient.service.RehabRecordSupport;
import com.fitness.modules.therapist.dto.TherapistProfileRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 康复师端业务：工作台、申请受理/拒绝/完成、患者服务与授权数据查看、指导建议、个人资料。
 */
@Service
@RequiredArgsConstructor
public class TherapistService {

    private final UserMapper userMapper;
    private final PatientMapper patientMapper;
    private final TherapistMapper therapistMapper;
    private final HelpRequestMapper helpRequestMapper;
    private final AuthorizationMapper authorizationMapper;
    private final ChatSessionMapper chatSessionMapper;
    private final GuidanceMapper guidanceMapper;
    private final ExerciseRecordMapper exerciseRecordMapper;
    private final DiscomfortRecordMapper discomfortRecordMapper;
    private final DictMapper dictMapper;
    private final RehabProfileSupport rehabProfileSupport;
    private final RehabRecordSupport rehabRecordSupport;

    private static final Set<String> ALL_STATUS = Set.of("pending", "accepted", "serving", "completed", "rejected");

    public Therapist requireTherapist(Long userId) {
        Therapist t = therapistMapper.selectOne(new LambdaQueryWrapper<Therapist>().eq(Therapist::getUserId, userId));
        if (t == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "康复师档案不存在");
        }
        if (!"approved".equals(t.getAuditStatus())) {
            throw new BusinessException(ResultCode.AUDIT_NOT_PASSED);
        }
        return t;
    }

    // ================= 工作台 =================

    public Map<String, Object> home(Long userId) {
        Therapist therapist = requireTherapist(userId);
        List<HelpRequest> all = helpRequestMapper.selectList(new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getTherapistId, therapist.getId()));

        long pending = all.stream().filter(r -> "pending".equals(r.getStatus())).count();
        long serving = all.stream().filter(r -> "serving".equals(r.getStatus()) || "accepted".equals(r.getStatus())).count();
        long completed = all.stream().filter(r -> "completed".equals(r.getStatus())).count();
        long rejected = all.stream().filter(r -> "rejected".equals(r.getStatus())).count();
        long patients = all.stream()
                .filter(r -> "serving".equals(r.getStatus()) || "accepted".equals(r.getStatus()))
                .map(HelpRequest::getPatientId).distinct().count();

        List<Map<String, Object>> pendingList = all.stream()
                .filter(r -> "pending".equals(r.getStatus()))
                .sorted((a, b) -> {
                    if (a.getCreatedAt() == null) return 1;
                    if (b.getCreatedAt() == null) return -1;
                    return b.getCreatedAt().compareTo(a.getCreatedAt());
                })
                .limit(5)
                .map(this::requestMap)
                .collect(Collectors.toList());

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("pending", pending);
        stats.put("serving", serving);
        stats.put("completed", completed);
        stats.put("rejected", rejected);
        stats.put("patients", patients);
        stats.put("total", all.size());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stats", stats);
        result.put("pendingList", pendingList);
        result.put("therapistName", nameOf(userId));
        return result;
    }

    // ================= 求助申请 =================

    public List<Map<String, Object>> requests(Long userId, String status) {
        Therapist therapist = requireTherapist(userId);
        if (status != null && !status.isBlank() && !"all".equals(status) && !ALL_STATUS.contains(status)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的申请状态筛选");
        }
        LambdaQueryWrapper<HelpRequest> qw = new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getTherapistId, therapist.getId())
                .orderByDesc(HelpRequest::getCreatedAt)
                .orderByDesc(HelpRequest::getId);
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            qw.eq(HelpRequest::getStatus, status);
        }
        return helpRequestMapper.selectList(qw).stream().map(this::requestMap).collect(Collectors.toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> accept(Long userId, Long requestId) {
        Therapist therapist = requireTherapist(userId);
        HelpRequest request = requireOwnRequest(therapist, requestId);
        if (!"pending".equals(request.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "仅待处理的申请可以受理");
        }
        LocalDateTime now = LocalDateTime.now();
        request.setStatus("serving");
        request.setAcceptedAt(now);
        request.setUpdatedAt(now);
        helpRequestMapper.updateById(request);

        ChatSession existing = chatSessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getRequestId, requestId));
        if (existing == null) {
            ChatSession session = new ChatSession();
            session.setRequestId(requestId);
            session.setPatientId(request.getPatientId());
            session.setTherapistId(request.getTherapistId());
            session.setStatus("active");
            chatSessionMapper.insert(session);
        }
        return requestMap(helpRequestMapper.selectById(requestId));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> reject(Long userId, Long requestId, String reason) {
        Therapist therapist = requireTherapist(userId);
        HelpRequest request = requireOwnRequest(therapist, requestId);
        if (!"pending".equals(request.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "仅待处理的申请可以拒绝");
        }
        String text = reason == null ? "" : reason.trim();
        if (text.length() > 500) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "拒绝原因不能超过500字");
        }
        request.setStatus("rejected");
        request.setRejectReason(text.isEmpty() ? null : text);
        request.setUpdatedAt(LocalDateTime.now());
        helpRequestMapper.updateById(request);
        return requestMap(helpRequestMapper.selectById(requestId));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> complete(Long userId, Long requestId) {
        Therapist therapist = requireTherapist(userId);
        HelpRequest request = requireOwnRequest(therapist, requestId);
        if (!("serving".equals(request.getStatus()) || "accepted".equals(request.getStatus()))) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "仅服务中的申请可以标记完成");
        }
        LocalDateTime now = LocalDateTime.now();
        request.setStatus("completed");
        request.setCompletedAt(now);
        request.setUpdatedAt(now);
        helpRequestMapper.updateById(request);

        ChatSession session = chatSessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getRequestId, requestId));
        if (session != null && !"read_only".equals(session.getStatus())) {
            session.setStatus("read_only");
            session.setClosedAt(now);
            chatSessionMapper.updateById(session);
        }
        return requestMap(helpRequestMapper.selectById(requestId));
    }

    // ================= 患者服务 =================

    /**
     * @param status serving(默认，服务中) / completed(已完成) / all(除待处理、已拒绝外)
     */
    public List<Map<String, Object>> patients(Long userId, String status) {
        Therapist therapist = requireTherapist(userId);
        LambdaQueryWrapper<HelpRequest> qw = new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getTherapistId, therapist.getId())
                .orderByDesc(HelpRequest::getCreatedAt)
                .orderByDesc(HelpRequest::getId);
        if (status == null || status.isBlank() || "serving".equals(status)) {
            qw.in(HelpRequest::getStatus, "serving", "accepted");
        } else if ("completed".equals(status)) {
            qw.eq(HelpRequest::getStatus, "completed");
        } else if (!"all".equals(status)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的患者服务状态筛选");
        } else {
            qw.in(HelpRequest::getStatus, "serving", "accepted", "completed");
        }
        return helpRequestMapper.selectList(qw).stream().map(this::requestMap).collect(Collectors.toList());
    }

    /**
     * 查看患者数据：仅在当前康复师与该患者存在服务关系，且按申请授权范围返回数据。
     * 授权范围：basic 基本资料（含当前康复档案）；exercise 近30天运动记录；discomfort 近30天不适记录。
     */
    public Map<String, Object> patientData(Long userId, Long requestId) {
        Therapist therapist = requireTherapist(userId);
        HelpRequest request = requireOwnRequest(therapist, requestId);
        if ("pending".equals(request.getStatus()) || "rejected".equals(request.getStatus())) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "该申请尚未受理或已被拒绝，无法查看患者数据");
        }
        Patient patient = patientMapper.selectById(request.getPatientId());
        if (patient == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "患者档案不存在");
        }
        User pUser = userMapper.selectById(patient.getUserId());
        List<String> types = authTypesOf(requestId);
        LocalDateTime from = LocalDateTime.now().minusDays(30);

        Map<String, Object> data = new LinkedHashMap<>();
        // basic 始终授权
        Map<String, Object> basic = new LinkedHashMap<>();
        basic.put("name", pUser == null ? "" : pUser.getRealName());
        basic.put("gender", patient.getGender());
        basic.put("birthDate", patient.getBirthDate());
        basic.put("height", patient.getHeight());
        basic.put("weight", patient.getWeight());
        basic.put("medicalHistory", patient.getMedicalHistory());
        // 当前康复档案属于基本资料（默认授权），仅在申请受理/完成后可查看
        basic.putAll(rehabProfileSupport.rehabFields(patient));
        data.put("basic", basic);

        // 仅用于在已授权运动记录时，为不适记录补充关联运动名称
        Map<Long, String> exerciseNames = new LinkedHashMap<>();
        if (types.contains("exercise")) {
            List<Map<String, Object>> exercises = exerciseRecordMapper.selectList(new LambdaQueryWrapper<ExerciseRecord>()
                            .eq(ExerciseRecord::getPatientId, patient.getId())
                            .ge(ExerciseRecord::getExerciseDate, from.toLocalDate())
                            .orderByDesc(ExerciseRecord::getExerciseDate)
                            .orderByDesc(ExerciseRecord::getId)).stream()
                    .map(e -> {
                        String displayName = rehabRecordSupport.exerciseDisplay(e);
                        exerciseNames.put(e.getId(), displayName);
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("id", e.getId());
                        m.put("exerciseCode", e.getExerciseCode());
                        m.put("exerciseType", displayName);
                        m.put("exerciseDate", e.getExerciseDate());
                        m.put("duration", e.getDuration());
                        m.put("sets", e.getSets());
                        m.put("reps", e.getReps());
                        m.put("intensity", e.getIntensity());
                        m.put("intensityText", rehabRecordSupport.textOf(RehabRecordSupport.DICT_INTENSITY, e.getIntensity()));
                        m.put("rpe", e.getRpe());
                        m.put("painBefore", e.getPainBefore());
                        m.put("painAfter", e.getPainAfter());
                        m.put("completionStatus", e.getCompletionStatus());
                        m.put("completionStatusText", rehabRecordSupport.textOf(RehabRecordSupport.DICT_COMPLETION, e.getCompletionStatus()));
                        m.put("stopReason", e.getStopReason());
                        m.put("remark", e.getRemark());
                        return m;
                    }).collect(Collectors.toList());
            data.put("exercises", exercises);
        }
        if (types.contains("discomfort")) {
            List<Map<String, Object>> discomforts = discomfortRecordMapper.selectList(new LambdaQueryWrapper<DiscomfortRecord>()
                            .eq(DiscomfortRecord::getPatientId, patient.getId())
                            .ge(DiscomfortRecord::getOccurTime, from)
                            .orderByDesc(DiscomfortRecord::getOccurTime)
                            .orderByDesc(DiscomfortRecord::getId)).stream()
                    .map(d -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("id", d.getId());
                        m.put("exerciseRecordId", d.getExerciseRecordId());
                        m.put("linkedExerciseType", d.getExerciseRecordId() == null ? null
                                : exerciseNames.get(d.getExerciseRecordId()));
                        String bodyPartCode = d.getBodyPartCode();
                        if (bodyPartCode == null || bodyPartCode.isBlank()) {
                            bodyPartCode = rehabRecordSupport.inferBodyPartCode(d.getBodyPart());
                        }
                        m.put("bodyPartCode", bodyPartCode);
                        m.put("bodyPart", rehabRecordSupport.bodyPartDisplay(d));
                        m.put("symptomType", d.getSymptomType());
                        m.put("symptomTypeText", rehabRecordSupport.textOf(RehabRecordSupport.DICT_SYMPTOM, d.getSymptomType()));
                        m.put("description", d.getDescription());
                        m.put("occurTime", d.getOccurTime());
                        m.put("severity", d.getSeverity());
                        m.put("severityText", rehabRecordSupport.textOf(RehabRecordSupport.DICT_SEVERITY, d.getSeverity()));
                        m.put("painScore", d.getPainScore());
                        m.put("durationMinutes", d.getDurationMinutes());
                        m.put("triggerScene", d.getTriggerScene());
                        m.put("triggerSceneText", rehabRecordSupport.textOf(RehabRecordSupport.DICT_TRIGGER, d.getTriggerScene()));
                        m.put("remark", d.getRemark());
                        return m;
                    }).collect(Collectors.toList());
            data.put("discomforts", discomforts);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("request", requestMap(request));
        result.put("authTypes", types);
        result.put("data", data);
        return result;
    }

    // ================= 指导建议 =================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveGuidance(Long userId, Long requestId, String content) {
        Therapist therapist = requireTherapist(userId);
        HelpRequest request = requireOwnRequest(therapist, requestId);
        if (!("serving".equals(request.getStatus()) || "accepted".equals(request.getStatus())
                || "completed".equals(request.getStatus()))) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "仅已受理的申请可以填写指导建议");
        }
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "指导建议内容不能为空");
        }
        if (text.length() > 2000) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "指导建议不能超过2000字");
        }
        LocalDateTime now = LocalDateTime.now();
        Guidance guidance = guidanceMapper.selectOne(new LambdaQueryWrapper<Guidance>()
                .eq(Guidance::getRequestId, requestId).last("LIMIT 1"));
        if (guidance == null) {
            guidance = new Guidance();
            guidance.setRequestId(requestId);
            guidance.setTherapistId(therapist.getId());
            guidance.setContent(text);
            guidance.setUpdatedAt(now);
            guidanceMapper.insert(guidance);
        } else {
            guidance.setTherapistId(therapist.getId());
            guidance.setContent(text);
            guidance.setUpdatedAt(now);
            guidanceMapper.updateById(guidance);
        }
        Guidance saved = guidanceMapper.selectById(guidance.getId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", saved.getId());
        m.put("requestId", requestId);
        m.put("content", saved.getContent());
        m.put("createdAt", saved.getCreatedAt());
        m.put("updatedAt", saved.getUpdatedAt());
        return m;
    }

    // ================= 个人资料 =================

    public Map<String, Object> profile(Long userId) {
        User user = userMapper.selectById(userId);
        Therapist t = requireTherapist(userId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", user.getId());
        m.put("username", user.getUsername());
        m.put("realName", user.getRealName());
        m.put("phone", user.getPhone());
        m.put("specialty", t.getSpecialty());
        m.put("title", t.getTitle());
        m.put("introduction", t.getIntroduction());
        m.put("auditStatus", t.getAuditStatus());
        m.put("source", t.getSource());
        return m;
    }

    public List<String> specialties() {
        return dictMapper.selectList(new LambdaQueryWrapper<Dict>()
                        .eq(Dict::getDictType, "specialty")
                        .eq(Dict::getEnabled, 1)
                        .orderByAsc(Dict::getSort)).stream()
                .map(Dict::getDictName).collect(Collectors.toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateProfile(Long userId, TherapistProfileRequest req) {
        User user = userMapper.selectById(userId);
        Therapist t = requireTherapist(userId);
        String realName = req.getRealName() == null ? "" : req.getRealName().trim();
        if (realName.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "姓名不能为空");
        }
        String specialty = req.getSpecialty() == null ? "" : req.getSpecialty().trim();
        if (!specialties().contains(specialty)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的专业方向");
        }
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getRealName, realName)
                .set(User::getPhone, req.getPhone())
                .set(User::getUpdatedAt, LocalDateTime.now()));
        therapistMapper.update(null, new LambdaUpdateWrapper<Therapist>()
                .eq(Therapist::getId, t.getId())
                .set(Therapist::getSpecialty, specialty)
                .set(Therapist::getTitle, req.getTitle())
                .set(Therapist::getIntroduction, req.getIntroduction())
                .set(Therapist::getUpdatedAt, LocalDateTime.now()));
        return profile(userId);
    }

    // ================= 私有方法 =================

    private HelpRequest requireOwnRequest(Therapist therapist, Long requestId) {
        HelpRequest request = helpRequestMapper.selectById(requestId);
        if (request == null || !request.getTherapistId().equals(therapist.getId())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "求助申请不存在");
        }
        return request;
    }

    private List<String> authTypesOf(Long requestId) {
        return authorizationMapper.selectList(new LambdaQueryWrapper<Authorization>()
                        .eq(Authorization::getRequestId, requestId)).stream()
                .map(Authorization::getAuthType).collect(Collectors.toList());
    }

    private String nameOf(Long userId) {
        User u = userMapper.selectById(userId);
        return u == null ? "" : u.getRealName();
    }

    private Map<String, Object> requestMap(HelpRequest r) {
        Patient patient = patientMapper.selectById(r.getPatientId());
        User pUser = patient == null ? null : userMapper.selectById(patient.getUserId());
        Therapist therapist = therapistMapper.selectById(r.getTherapistId());
        User tUser = therapist == null ? null : userMapper.selectById(therapist.getUserId());
        List<String> types = authTypesOf(r.getId());
        Guidance guidance = guidanceMapper.selectOne(new LambdaQueryWrapper<Guidance>()
                .eq(Guidance::getRequestId, r.getId()).last("LIMIT 1"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("patientId", r.getPatientId());
        m.put("patientName", pUser == null ? "未知患者" : pUser.getRealName());
        m.put("therapistId", r.getTherapistId());
        m.put("therapistName", tUser == null ? "未知康复师" : tUser.getRealName());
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
        // 康复档案仅在受理后向康复师展示摘要，待处理/已拒绝申请不泄露档案信息
        boolean authorized = !"pending".equals(r.getStatus()) && !"rejected".equals(r.getStatus());
        m.put("rehabSummary", authorized ? rehabProfileSupport.rehabSummary(patient) : null);
        m.put("rehabCompleted", authorized && rehabProfileSupport.isCoreComplete(patient));
        return m;
    }

}
