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
import com.fitness.entity.RiskAlert;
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
import com.fitness.modules.patient.service.PatientService;
import com.fitness.modules.patient.service.RehabProfileSupport;
import com.fitness.modules.patient.service.RehabRecordSupport;
import com.fitness.modules.patient.service.RiskService;
import com.fitness.modules.therapist.dto.TherapistProfileRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
    private final RiskService riskService;
    private final PatientService patientService;

    private static final Set<String> ALL_STATUS = Set.of("pending", "serving", "completed", "rejected", "withdrawn");
    private static final List<String> AUTH_ORDER = List.of("basic", "exercise", "discomfort", "ai_summary");
    private static final String AUTH_RULE_TEXT =
            "授权范围包含申请提交前30天及服务期间持续更新的数据；患者可随时撤销可选授权（基本资料默认授权且不可撤销）；服务完成后默认不能查看完成后新增的数据。";
    private static final int GUIDANCE_SAVE_MAX_ATTEMPTS = 5;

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
        long serving = all.stream().filter(r -> "serving".equals(r.getStatus())).count();
        long completed = all.stream().filter(r -> "completed".equals(r.getStatus())).count();
        long rejected = all.stream().filter(r -> "rejected".equals(r.getStatus())).count();
        long withdrawn = all.stream().filter(r -> "withdrawn".equals(r.getStatus())).count();
        long patients = all.stream()
                .filter(r -> "serving".equals(r.getStatus()))
                .map(HelpRequest::getPatientId).distinct().count();

        List<HelpRequest> pendingRows = all.stream()
                .filter(r -> "pending".equals(r.getStatus()))
                .collect(Collectors.toList());
        List<HelpRequest> servingRows = all.stream()
                .filter(r -> "serving".equals(r.getStatus()))
                .collect(Collectors.toList());
        List<Long> listIds = new ArrayList<>();
        pendingRows.forEach(r -> listIds.add(r.getId()));
        servingRows.forEach(r -> listIds.add(r.getId()));
        Map<Long, RiskAlert> riskIndex = riskService.alertsByHelpRequests(listIds);
        if (riskIndex == null) {
            riskIndex = new LinkedHashMap<>();
        }
        final Map<Long, RiskAlert> riskMap = riskIndex;

        // 待处理申请：高风险/中风险优先，其次按提交时间倒序
        List<Map<String, Object>> pendingList = pendingRows.stream()
                .map(r -> requestMap(r, riskMap.get(r.getId())))
                .sorted((a, b) -> {
                    int c = Integer.compare(riskRankOf(a.get("riskLevel")), riskRankOf(b.get("riskLevel")));
                    if (c != 0) return c;
                    return compareCreated(a, b, false);
                })
                .limit(5)
                .collect(Collectors.toList());

        // 服务中患者：紧急程度优先，其次风险等级、再按最新提交时间倒序
        List<Map<String, Object>> servingList = servingRows.stream()
                .map(r -> requestMap(r, riskMap.get(r.getId())))
                .sorted((a, b) -> {
                    int c = Integer.compare(urgencyRank(a.get("urgency")), urgencyRank(b.get("urgency")));
                    if (c != 0) return c;
                    c = Integer.compare(riskRankOf(a.get("riskLevel")), riskRankOf(b.get("riskLevel")));
                    if (c != 0) return c;
                    return compareCreated(a, b, false);
                })
                .limit(5)
                .collect(Collectors.toList());

        // 模块4：未处理的风险预警（待处理 + 已求助），按高风险优先、再按提交时间倒序
        List<Map<String, Object>> openRisk = riskService.therapistAlerts(userId, "open");
        if (openRisk == null) {
            openRisk = new ArrayList<>();
        }
        long riskHigh = openRisk.stream().filter(a -> "high".equals(a.get("riskLevel"))).count();
        long riskHelpRequested = openRisk.stream().filter(a -> "help_requested".equals(a.get("status"))).count();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("pending", pending);
        stats.put("serving", serving);
        stats.put("completed", completed);
        stats.put("rejected", rejected);
        stats.put("withdrawn", withdrawn);
        stats.put("patients", patients);
        stats.put("total", all.size());
        stats.put("riskOpen", openRisk.size());
        stats.put("riskHigh", riskHigh);
        stats.put("riskHelpRequested", riskHelpRequested);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stats", stats);
        result.put("pendingList", pendingList);
        result.put("servingList", servingList);
        result.put("riskList", openRisk.size() > 5 ? openRisk.subList(0, 5) : openRisk);
        result.put("therapistName", nameOf(userId));
        return result;
    }

    // ================= 风险预警（模块4） =================

    /** 风险预警待办列表：默认 open（待处理 + 已求助），高风险优先、再按提交时间倒序 */
    public List<Map<String, Object>> riskAlerts(Long userId, String status) {
        return riskService.therapistAlerts(userId, status);
    }

    /** 有中高风险预警的患者汇总（仅本人求助申请关联的预警） */
    public List<Map<String, Object>> riskPatients(Long userId) {
        return riskService.therapistRiskPatients(userId);
    }

    /**
     * 患者风险历史：仅当康复师与该患者存在已受理/服务中/已完成的服务关系，
     * 且该申请授权了运动或不适记录时才可查看；待处理、已拒绝的申请一律不可查看。
     */
    public Map<String, Object> patientRiskHistory(Long userId, Long patientId) {
        Therapist therapist = requireTherapist(userId);
        Patient patient = patientId == null ? null : patientMapper.selectById(patientId);
        if (patient == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "患者档案不存在");
        }
        List<HelpRequest> relations = helpRequestMapper.selectList(new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getTherapistId, therapist.getId())
                .eq(HelpRequest::getPatientId, patientId));
        // 模块6（方案A）：每个来源类型按“有效授权 + [申请提交前30天, 完成时间/当前]”合并可见窗口
        Map<String, LocalDateTime[]> windows = new LinkedHashMap<>();
        boolean served = false;
        for (HelpRequest relation : relations) {
            if (!RiskService.SERVED_REQUEST_STATUS.contains(relation.getStatus())) {
                continue;
            }
            served = true;
            LocalDateTime createdAt = relation.getCreatedAt() == null ? LocalDateTime.now() : relation.getCreatedAt();
            LocalDateTime from = createdAt.minusDays(30);
            LocalDateTime to = "completed".equals(relation.getStatus()) && relation.getCompletedAt() != null
                    ? relation.getCompletedAt() : LocalDateTime.now();
            List<String> types = authTypesOf(relation.getId());
            if (types.contains("exercise")) {
                mergeWindow(windows, RiskService.SOURCE_EXERCISE, from, to);
            }
            if (types.contains("discomfort")) {
                mergeWindow(windows, RiskService.SOURCE_DISCOMFORT, from, to);
            }
        }
        if (!served) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(),
                    "该患者的求助尚未受理、已被拒绝或已撤回，无法查看风险历史");
        }
        if (windows.isEmpty()) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "该患者未授权查看运动或不适记录，无法查看风险历史");
        }
        return riskHistoryWithinWindows(patient, windows);
    }

    private void mergeWindow(Map<String, LocalDateTime[]> windows, String sourceType,
                             LocalDateTime from, LocalDateTime to) {
        LocalDateTime[] existing = windows.get(sourceType);
        if (existing == null) {
            windows.put(sourceType, new LocalDateTime[]{from, to});
        } else {
            if (from.isBefore(existing[0])) {
                existing[0] = from;
            }
            if (to.isAfter(existing[1])) {
                existing[1] = to;
            }
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> riskHistoryWithinWindows(Patient patient, Map<String, LocalDateTime[]> windows) {
        List<Map<String, Object>> alerts = new ArrayList<>();
        LocalDateTime windowStart = null;
        LocalDateTime windowEnd = null;
        for (Map.Entry<String, LocalDateTime[]> entry : windows.entrySet()) {
            LocalDateTime[] w = entry.getValue();
            if (windowStart == null || w[0].isBefore(windowStart)) {
                windowStart = w[0];
            }
            if (windowEnd == null || w[1].isAfter(windowEnd)) {
                windowEnd = w[1];
            }
            Map<String, Object> part = riskService.patientRiskHistory(patient.getId(),
                    Set.of(entry.getKey()), w[0], w[1]);
            if (part != null && part.get("alerts") instanceof List) {
                for (Object item : (List<?>) part.get("alerts")) {
                    if (item instanceof Map) {
                        alerts.add((Map<String, Object>) item);
                    }
                }
            }
        }
        alerts.sort((a, b) -> compareMapTimeDesc(a.get("createdAt"), b.get("createdAt")));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("patientId", patient.getId());
        User pUser = patient.getUserId() == null ? null : userMapper.selectById(patient.getUserId());
        result.put("patientName", pUser == null ? "患者" : pUser.getRealName());
        result.put("windowStart", windowStart);
        result.put("windowEnd", windowEnd);
        result.put("authRuleText", AUTH_RULE_TEXT);
        result.put("total", alerts.size());
        result.put("alerts", alerts);
        return result;
    }

    private static int compareMapTimeDesc(Object a, Object b) {
        LocalDateTime ta = a instanceof LocalDateTime ? (LocalDateTime) a : null;
        LocalDateTime tb = b instanceof LocalDateTime ? (LocalDateTime) b : null;
        if (ta == null && tb == null) {
            return 0;
        }
        if (ta == null) {
            return 1;
        }
        if (tb == null) {
            return -1;
        }
        return tb.compareTo(ta);
    }

    // ================= 求助申请 =================

    public List<Map<String, Object>> requests(Long userId, String status) {
        return requests(userId, status, null, null, null, null, null);
    }

    /**
     * 求助处理列表：支持按状态、风险等级、紧急程度、提交日期筛选，以及按风险/紧急程度/提交时间排序。
     *
     * @param riskLevel high / medium / low / none（无关联风险）
     * @param urgency   normal / urgent / emergency
     * @param sort      risk（默认：风险优先再按提交时间倒序）/ time_desc / time_asc / urgency
     * @param dateFrom  提交日期起始 yyyy-MM-dd
     * @param dateTo    提交日期结束 yyyy-MM-dd
     */
    public List<Map<String, Object>> requests(Long userId, String status, String riskLevel,
                                              String urgency, String sort, String dateFrom, String dateTo) {
        Therapist therapist = requireTherapist(userId);
        if (status != null && !status.isBlank() && !"all".equals(status) && !ALL_STATUS.contains(status)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的申请状态筛选");
        }
        String riskFilter = normalizeQueryFilter(riskLevel);
        if (riskFilter != null && !List.of("high", "medium", "low", "none").contains(riskFilter)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的风险等级筛选");
        }
        String urgencyFilter = normalizeQueryFilter(urgency);
        if (urgencyFilter != null && !List.of("normal", "urgent", "emergency").contains(urgencyFilter)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的紧急程度筛选");
        }
        String sortKey = sort == null || sort.isBlank() ? "risk" : sort.trim().toLowerCase(java.util.Locale.ROOT);
        if (!List.of("risk", "time_desc", "time_asc", "urgency").contains(sortKey)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的排序方式");
        }
        LocalDate from = parseDateFilter(dateFrom, "开始日期");
        LocalDate to = parseDateFilter(dateTo, "结束日期");
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "提交日期开始不能晚于结束日期");
        }

        LambdaQueryWrapper<HelpRequest> qw = new LambdaQueryWrapper<HelpRequest>()
                .eq(HelpRequest::getTherapistId, therapist.getId())
                .orderByDesc(HelpRequest::getCreatedAt)
                .orderByDesc(HelpRequest::getId);
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            qw.eq(HelpRequest::getStatus, status);
        }
        if (urgencyFilter != null) {
            qw.eq(HelpRequest::getUrgency, urgencyFilter);
        }
        if (from != null) {
            qw.ge(HelpRequest::getCreatedAt, from.atStartOfDay());
        }
        if (to != null) {
            qw.le(HelpRequest::getCreatedAt, to.atTime(23, 59, 59));
        }
        List<HelpRequest> rows = helpRequestMapper.selectList(qw);
        Map<Long, RiskAlert> riskIndex = riskService.alertsByHelpRequests(
                rows.stream().map(HelpRequest::getId).collect(Collectors.toList()));
        if (riskIndex == null) {
            riskIndex = new LinkedHashMap<>();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (HelpRequest r : rows) {
            Map<String, Object> m = requestMap(r, riskIndex.get(r.getId()));
            Object level = m.get("riskLevel");
            if (riskFilter != null) {
                if ("none".equals(riskFilter)) {
                    if (level != null) continue;
                } else if (!riskFilter.equals(level)) {
                    continue;
                }
            }
            result.add(m);
        }
        final String finalSort = sortKey;
        result.sort((a, b) -> {
            int c;
            if ("time_asc".equals(finalSort)) {
                return compareCreated(a, b, true);
            }
            if ("time_desc".equals(finalSort)) {
                return compareCreated(a, b, false);
            }
            if ("urgency".equals(finalSort)) {
                c = Integer.compare(urgencyRank(a.get("urgency")), urgencyRank(b.get("urgency")));
                if (c != 0) return c;
            }
            // risk（默认）与 urgency 的次级排序：风险等级优先，再按提交时间倒序
            c = Integer.compare(riskRankOf(a.get("riskLevel")), riskRankOf(b.get("riskLevel")));
            if (c != 0) return c;
            return compareCreated(a, b, false);
        });
        return result;
    }

    private static String normalizeQueryFilter(String value) {
        if (value == null) return null;
        String v = value.trim();
        if (v.isEmpty() || "all".equalsIgnoreCase(v) || "全部".equals(v)) return null;
        return v.toLowerCase(java.util.Locale.ROOT);
    }

    private static LocalDate parseDateFilter(String value, String label) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value.trim(), DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException e) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), label + "格式应为 yyyy-MM-dd");
        }
    }

    private static int riskRankOf(Object level) {
        if (level == null) return 3;
        return RiskService.levelRank((String) level);
    }

    private static int urgencyRank(Object urgency) {
        if ("emergency".equals(urgency)) return 0;
        if ("urgent".equals(urgency)) return 1;
        if ("normal".equals(urgency)) return 2;
        return 3;
    }

    private static int compareCreated(Map<String, Object> a, Map<String, Object> b, boolean asc) {
        LocalDateTime ta = a.get("createdAt") instanceof LocalDateTime ? (LocalDateTime) a.get("createdAt") : null;
        LocalDateTime tb = b.get("createdAt") instanceof LocalDateTime ? (LocalDateTime) b.get("createdAt") : null;
        if (ta == null && tb == null) return 0;
        if (ta == null) return 1;
        if (tb == null) return -1;
        int c = ta.compareTo(tb);
        return asc ? c : -c;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> accept(Long userId, Long requestId) {
        Therapist therapist = requireTherapist(userId);
        HelpRequest request = requireOwnRequest(therapist, requestId);
        if (!"pending".equals(request.getStatus())) {
            throw stateChanged("仅待处理的申请可以受理");
        }
        LocalDateTime now = LocalDateTime.now();
        // 状态流转使用“原状态”条件原子更新；并发下只有一个请求能更新成功
        int updated = helpRequestMapper.update(null, new LambdaUpdateWrapper<HelpRequest>()
                .eq(HelpRequest::getId, requestId)
                .eq(HelpRequest::getStatus, "pending")
                .set(HelpRequest::getStatus, "serving")
                .set(HelpRequest::getAcceptedAt, now)
                .set(HelpRequest::getUpdatedAt, now));
        if (updated == 0) {
            throw stateChanged("仅待处理的申请可以受理");
        }
        request.setStatus("serving");
        request.setAcceptedAt(now);
        request.setUpdatedAt(now);

        ChatSession existing = chatSessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getRequestId, requestId));
        if (existing == null) {
            ChatSession session = new ChatSession();
            session.setRequestId(requestId);
            session.setPatientId(request.getPatientId());
            session.setTherapistId(request.getTherapistId());
            session.setStatus("active");
            try {
                chatSessionMapper.insert(session);
            } catch (DuplicateKeyException e) {
                // 唯一键 uk_session_request 兜底：并发受理时复用已创建的会话，不产生重复会话
            }
        }
        return requestMap(helpRequestMapper.selectById(requestId));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> reject(Long userId, Long requestId, String reason) {
        Therapist therapist = requireTherapist(userId);
        HelpRequest request = requireOwnRequest(therapist, requestId);
        String text = reason == null ? "" : reason.trim();
        if (text.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "请填写拒绝原因");
        }
        if (text.length() > 500) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "拒绝原因不能超过500字");
        }
        if (!"pending".equals(request.getStatus())) {
            throw stateChanged("仅待处理的申请可以拒绝");
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = helpRequestMapper.update(null, new LambdaUpdateWrapper<HelpRequest>()
                .eq(HelpRequest::getId, requestId)
                .eq(HelpRequest::getStatus, "pending")
                .set(HelpRequest::getStatus, "rejected")
                .set(HelpRequest::getRejectReason, text)
                .set(HelpRequest::getUpdatedAt, now));
        if (updated == 0) {
            throw stateChanged("仅待处理的申请可以拒绝");
        }
        request.setStatus("rejected");
        request.setRejectReason(text);
        request.setUpdatedAt(now);
        // 关联风险预警从“已求助”回到“待处理”，患者可重新发起求助
        riskService.revertHelpRequest(requestId);
        return requestMap(helpRequestMapper.selectById(requestId));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> complete(Long userId, Long requestId) {
        Therapist therapist = requireTherapist(userId);
        HelpRequest request = requireOwnRequest(therapist, requestId);
        if (!"serving".equals(request.getStatus())) {
            throw stateChanged("仅服务中的申请可以标记完成");
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = helpRequestMapper.update(null, new LambdaUpdateWrapper<HelpRequest>()
                .eq(HelpRequest::getId, requestId)
                .eq(HelpRequest::getStatus, "serving")
                .set(HelpRequest::getStatus, "completed")
                .set(HelpRequest::getCompletedAt, now)
                .set(HelpRequest::getUpdatedAt, now));
        if (updated == 0) {
            throw stateChanged("仅服务中的申请可以标记完成");
        }
        request.setStatus("completed");
        request.setCompletedAt(now);
        request.setUpdatedAt(now);

        ChatSession session = chatSessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getRequestId, requestId));
        if (session != null && !"read_only".equals(session.getStatus())) {
            chatSessionMapper.update(null, new LambdaUpdateWrapper<ChatSession>()
                    .eq(ChatSession::getId, session.getId())
                    .eq(ChatSession::getStatus, "active")
                    .set(ChatSession::getStatus, "read_only")
                    .set(ChatSession::getClosedAt, now));
        }
        // 关联风险预警自动标记为已处理（患者一键求助的闭环）
        riskService.completeHelpRequest(requestId, userId);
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
            qw.eq(HelpRequest::getStatus, "serving");
        } else if ("completed".equals(status)) {
            qw.eq(HelpRequest::getStatus, "completed");
        } else if (!"all".equals(status)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的患者服务状态筛选");
        } else {
            qw.in(HelpRequest::getStatus, "serving", "completed");
        }
        List<HelpRequest> rows = helpRequestMapper.selectList(qw);
        Map<Long, RiskAlert> riskIndex = riskService.alertsByHelpRequests(
                rows.stream().map(HelpRequest::getId).collect(Collectors.toList()));
        if (riskIndex == null) {
            riskIndex = new LinkedHashMap<>();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (HelpRequest r : rows) {
            result.add(requestMap(r, riskIndex.get(r.getId())));
        }
        return result;
    }

    /**
     * 查看患者数据：仅在当前康复师与该患者存在服务关系，且按申请授权范围返回数据。
     * 授权范围：basic 基本资料（含当前康复档案）；exercise 近30天运动记录；discomfort 近30天不适记录。
     */
    public Map<String, Object> patientData(Long userId, Long requestId) {
        Therapist therapist = requireTherapist(userId);
        HelpRequest request = requireOwnRequest(therapist, requestId);
        if (!RiskService.SERVED_REQUEST_STATUS.contains(request.getStatus())) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(),
                    "该申请尚未受理、已被拒绝或已撤回，无法查看患者数据");
        }
        Patient patient = patientMapper.selectById(request.getPatientId());
        if (patient == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "患者档案不存在");
        }
        User pUser = userMapper.selectById(patient.getUserId());
        List<String> types = authTypesOf(requestId);
        // 模块6（方案A）：数据窗口 = [申请提交前30天, 完成时间或当前]；服务完成后不再返回完成后新增的数据
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime createdAt = request.getCreatedAt() == null ? now : request.getCreatedAt();
        LocalDateTime from = createdAt.minusDays(30);
        LocalDateTime to = "completed".equals(request.getStatus()) && request.getCompletedAt() != null
                ? request.getCompletedAt() : now;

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
                            .le(ExerciseRecord::getExerciseDate, to.toLocalDate())
                            .le(ExerciseRecord::getCreatedAt, to)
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
                            .le(DiscomfortRecord::getOccurTime, to)
                            .le(DiscomfortRecord::getCreatedAt, to)
                            .orderByDesc(DiscomfortRecord::getOccurTime)
                            .orderByDesc(DiscomfortRecord::getId)).stream()
                    .map(d -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("id", d.getId());
                        // 仅当前仍授权运动记录时返回关联运动标识与名称；撤销运动授权后不泄露关联运动记录ID
                        if (types.contains("exercise")) {
                            m.put("exerciseRecordId", d.getExerciseRecordId());
                            m.put("linkedExerciseType", d.getExerciseRecordId() == null ? null
                                    : exerciseNames.get(d.getExerciseRecordId()));
                        }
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

        // 模块4/6：风险提示历史随已授权的记录类别展示，并截断在当前申请的可见时间窗口内
        Map<String, LocalDateTime[]> riskWindows = new LinkedHashMap<>();
        if (types.contains("exercise")) {
            riskWindows.put(RiskService.SOURCE_EXERCISE, new LocalDateTime[]{from, to});
        }
        if (types.contains("discomfort")) {
            riskWindows.put(RiskService.SOURCE_DISCOMFORT, new LocalDateTime[]{from, to});
        }
        if (!riskWindows.isEmpty()) {
            Map<String, Object> riskHistory = riskHistoryWithinWindows(patient, riskWindows);
            data.put("riskHistory", riskHistory.get("alerts"));
        }

        // 模块5/6：阶段总结仅在患者本次申请显式授权 ai_summary 后返回；未授权不泄露任何总结内容；
        // 服务完成后仅返回完成时间及之前已生成的总结，不包含完成后新生成/更新的总结。
        boolean aiSummaryAuthorized = types.contains("ai_summary");
        data.put("aiSummaryAuthorized", aiSummaryAuthorized);
        if (aiSummaryAuthorized) {
            List<Map<String, Object>> stageSummaries = partialSummariesUntil(
                    patientService.summariesForPatient(patient.getId()), to, "completed".equals(request.getStatus()));
            data.put("stageSummaries", stageSummaries);
            data.put("aiSummaryNotice", stageSummaries.isEmpty()
                    ? "患者暂未生成阶段总结" : "已按患者授权展示阶段总结（共 " + stageSummaries.size() + " 条）");
        } else {
            data.put("stageSummaries", null);
            data.put("aiSummaryNotice", "患者未授权查看阶段总结，无法展示");
        }

        // 模块8：记录趋势仅基于本次申请已授权且在数据窗口内的记录计算，不扩大授权范围
        data.put("trends", buildTrends(types,
                (List<Map<String, Object>>) data.get("exercises"),
                (List<Map<String, Object>>) data.get("discomforts")));

        List<Map<String, Object>> guidanceVersions = guidanceVersions(requestId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("request", requestMap(request));
        result.put("authTypes", types);
        result.put("authItems", buildAuthItems(requestId));
        result.put("authEditable", false);
        result.put("windowStart", from);
        result.put("windowEnd", to);
        result.put("dataWindow", from + " 至 " + to);
        result.put("authRuleText", AUTH_RULE_TEXT);
        result.put("data", data);
        result.put("guidanceEditable", "serving".equals(request.getStatus()));
        result.put("guidanceVersions", guidanceVersions);
        result.put("latestGuidance", guidanceVersions.isEmpty() ? null : guidanceVersions.get(0));
        ChatSession chatSession = chatSessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getRequestId, requestId));
        if (chatSession == null) {
            result.put("chatSession", null);
        } else {
            Map<String, Object> chat = new LinkedHashMap<>();
            chat.put("id", chatSession.getId());
            chat.put("requestId", chatSession.getRequestId());
            chat.put("status", chatSession.getStatus());
            chat.put("readOnly", "read_only".equals(chatSession.getStatus()));
            chat.put("closedAt", chatSession.getClosedAt());
            result.put("chatSession", chat);
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> buildTrends(List<String> types,
                                           List<Map<String, Object>> exercises,
                                           List<Map<String, Object>> discomforts) {
        Map<String, Object> trends = new LinkedHashMap<>();
        boolean exerciseAuthorized = types.contains("exercise");
        boolean discomfortAuthorized = types.contains("discomfort");
        trends.put("exerciseAuthorized", exerciseAuthorized);
        trends.put("discomfortAuthorized", discomfortAuthorized);

        if (exerciseAuthorized && exercises != null) {
            Map<String, Object> ex = new LinkedHashMap<>();
            Set<LocalDate> days = new HashSet<>();
            long totalDuration = 0L;
            int durationCount = 0;
            double painSum = 0;
            int painCount = 0;
            List<Map<String, Object>> painPoints = new ArrayList<>();
            for (int i = exercises.size() - 1; i >= 0; i--) {
                Map<String, Object> e = exercises.get(i);
                Object dateVal = e.get("exerciseDate");
                if (dateVal instanceof LocalDate) {
                    days.add((LocalDate) dateVal);
                } else if (dateVal instanceof String && !((String) dateVal).isBlank()) {
                    try {
                        days.add(LocalDate.parse((String) dateVal));
                    } catch (DateTimeParseException ignored) {
                        // 日期格式异常时不影响其他统计
                    }
                }
                Object duration = e.get("duration");
                if (duration instanceof Number) {
                    totalDuration += ((Number) duration).longValue();
                    durationCount++;
                }
                Object painAfter = e.get("painAfter");
                if (painAfter instanceof Number) {
                    painSum += ((Number) painAfter).doubleValue();
                    painCount++;
                    Map<String, Object> point = new LinkedHashMap<>();
                    point.put("date", e.get("exerciseDate"));
                    point.put("painBefore", e.get("painBefore"));
                    point.put("painAfter", painAfter);
                    point.put("duration", duration);
                    point.put("exerciseType", e.get("exerciseType"));
                    painPoints.add(point);
                }
            }
            ex.put("count", exercises.size());
            ex.put("days", days.size());
            ex.put("totalDuration", totalDuration);
            ex.put("durationCount", durationCount);
            ex.put("avgPainAfter", painCount == 0 ? null : round1(painSum / painCount));
            ex.put("painCount", painCount);
            ex.put("painPoints", painPoints);
            trends.put("exercise", ex);
        } else {
            trends.put("exercise", null);
        }

        if (discomfortAuthorized && discomforts != null) {
            Map<String, Object> dis = new LinkedHashMap<>();
            double painSum = 0;
            int painCount = 0;
            Integer maxPain = null;
            int moderateSevere = 0;
            List<Map<String, Object>> painPoints = new ArrayList<>();
            for (int i = discomforts.size() - 1; i >= 0; i--) {
                Map<String, Object> d = discomforts.get(i);
                Object pain = d.get("painScore");
                if (pain instanceof Number) {
                    int p = ((Number) pain).intValue();
                    painSum += p;
                    painCount++;
                    if (maxPain == null || p > maxPain) {
                        maxPain = p;
                    }
                    Map<String, Object> point = new LinkedHashMap<>();
                    point.put("occurTime", d.get("occurTime"));
                    point.put("painScore", p);
                    point.put("bodyPart", d.get("bodyPart"));
                    point.put("symptomTypeText", d.get("symptomTypeText"));
                    painPoints.add(point);
                }
                Object severity = d.get("severity");
                if ("moderate".equals(severity) || "severe".equals(severity)) {
                    moderateSevere++;
                }
            }
            dis.put("count", discomforts.size());
            dis.put("painCount", painCount);
            dis.put("avgPainScore", painCount == 0 ? null : round1(painSum / painCount));
            dis.put("maxPainScore", maxPain);
            dis.put("moderateSevereCount", moderateSevere);
            dis.put("painPoints", painPoints);
            trends.put("discomfort", dis);
        } else {
            trends.put("discomfort", null);
        }
        return trends;
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private List<Map<String, Object>> buildAuthItems(Long requestId) {
        List<Authorization> rows = authorizationMapper.selectList(new LambdaQueryWrapper<Authorization>()
                .eq(Authorization::getRequestId, requestId).orderByAsc(Authorization::getId));
        if (rows == null) {
            rows = new ArrayList<>();
        }
        Map<String, Authorization> active = new LinkedHashMap<>();
        Map<String, Authorization> latest = new LinkedHashMap<>();
        for (Authorization row : rows) {
            if (row.getAuthType() == null) {
                continue;
            }
            latest.put(row.getAuthType(), row);
            if (row.getRevokedAt() == null) {
                active.put(row.getAuthType(), row);
            } else {
                active.remove(row.getAuthType());
            }
        }
        List<Map<String, Object>> authItems = new ArrayList<>();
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
            authItems.add(item);
        }
        return authItems;
    }

    private List<Map<String, Object>> guidanceVersions(Long requestId) {
        List<Guidance> versions = guidanceMapper.selectList(new LambdaQueryWrapper<Guidance>()
                .eq(Guidance::getRequestId, requestId)
                .orderByDesc(Guidance::getVersionNo)
                .orderByDesc(Guidance::getId));
        List<Map<String, Object>> versionList = new ArrayList<>();
        if (versions != null) {
            for (Guidance g : versions) {
                Map<String, Object> v = new LinkedHashMap<>();
                v.put("id", g.getId());
                v.put("requestId", g.getRequestId());
                v.put("versionNo", g.getVersionNo() == null ? 1 : g.getVersionNo());
                v.put("content", g.getContent());
                v.put("createdAt", g.getCreatedAt());
                v.put("updatedAt", g.getUpdatedAt() != null ? g.getUpdatedAt() : g.getCreatedAt());
                versionList.add(v);
            }
        }
        return versionList;
    }

    private List<Map<String, Object>> partialSummariesUntil(List<Map<String, Object>> summaries,
                                                            LocalDateTime to, boolean truncate) {
        if (summaries == null) {
            return new ArrayList<>();
        }
        if (!truncate || to == null) {
            return summaries;
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> s : summaries) {
            Object updated = s.get("updatedAt") != null ? s.get("updatedAt") : s.get("createdAt");
            if (!(updated instanceof LocalDateTime) || !((LocalDateTime) updated).isAfter(to)) {
                result.add(s);
            }
        }
        return result;
    }

    /**
     * 模块6：康复师端申请详情，汇总问题描述、授权范围（含已撤销记录）、最新指导与历史版本，
     * 用于康复师从申请列表直接进入同一“求助详情”处理受理、沟通、指导与完成。
     */
    public Map<String, Object> requestDetail(Long userId, Long requestId) {
        Therapist therapist = requireTherapist(userId);
        HelpRequest request = requireOwnRequest(therapist, requestId);
        RiskAlert alert = riskService.alertsByHelpRequests(List.of(requestId)).get(requestId);
        Map<String, Object> detail = new LinkedHashMap<>(requestMap(request, alert));
        List<Authorization> rows = authorizationMapper.selectList(new LambdaQueryWrapper<Authorization>()
                .eq(Authorization::getRequestId, requestId).orderByAsc(Authorization::getId));
        if (rows == null) {
            rows = new ArrayList<>();
        }
        Map<String, Authorization> active = new LinkedHashMap<>();
        Map<String, Authorization> latest = new LinkedHashMap<>();
        for (Authorization row : rows) {
            if (row.getAuthType() == null) {
                continue;
            }
            latest.put(row.getAuthType(), row);
            if (row.getRevokedAt() == null) {
                active.put(row.getAuthType(), row);
            } else {
                active.remove(row.getAuthType());
            }
        }
        List<Map<String, Object>> authItems = new ArrayList<>();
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
            authItems.add(item);
        }
        detail.put("authItems", authItems);
        detail.put("authRuleText", AUTH_RULE_TEXT);
        detail.put("authEditable", false);
        detail.put("guidanceEditable", "serving".equals(request.getStatus()));
        detail.put("statusHint", statusHint(request.getStatus()));

        List<Guidance> versions = guidanceMapper.selectList(new LambdaQueryWrapper<Guidance>()
                .eq(Guidance::getRequestId, requestId)
                .orderByDesc(Guidance::getVersionNo)
                .orderByDesc(Guidance::getId));
        List<Map<String, Object>> versionList = new ArrayList<>();
        if (versions != null) {
            for (Guidance g : versions) {
                Map<String, Object> v = new LinkedHashMap<>();
                v.put("id", g.getId());
                v.put("requestId", g.getRequestId());
                v.put("versionNo", g.getVersionNo() == null ? 1 : g.getVersionNo());
                v.put("content", g.getContent());
                v.put("createdAt", g.getCreatedAt());
                v.put("updatedAt", g.getUpdatedAt() != null ? g.getUpdatedAt() : g.getCreatedAt());
                versionList.add(v);
            }
        }
        detail.put("guidanceVersions", versionList);
        detail.put("latestGuidance", versionList.isEmpty() ? null : versionList.get(0));
        return detail;
    }

    private String statusHint(String status) {
        if ("pending".equals(status)) {
            return "待处理：可受理或拒绝该申请；受理前不能查看患者数据或发送消息。";
        }
        if ("serving".equals(status)) {
            return "服务中：可查看授权数据、在线沟通并保存指导建议（每次保存生成新版本）；完成后数据窗口与聊天将冻结。";
        }
        if ("completed".equals(status)) {
            return "已完成：服务数据与聊天记录转为只读，不能继续修改指导建议或查看完成后新增的数据。";
        }
        if ("rejected".equals(status)) {
            return "已拒绝：申请未受理，不能查看患者数据或发送消息。";
        }
        if ("withdrawn".equals(status)) {
            return "已撤回：患者已撤回申请，记录保留用于审计，不能查看患者数据或发送消息。";
        }
        return "";
    }

    // ================= 指导建议 =================

    /**
     * 模块6：每次保存指导建议都插入新版本（version_no 递增），保留历史版本，不无痕覆盖；
     * 仅服务中（serving）可以保存/修改，服务完成后禁止再修改。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveGuidance(Long userId, Long requestId, String content) {
        Therapist therapist = requireTherapist(userId);
        HelpRequest request = requireOwnRequest(therapist, requestId);
        if (!"serving".equals(request.getStatus())) {
            throw stateChanged("仅服务中的申请可以保存指导建议");
        }
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "指导建议内容不能为空");
        }
        if (text.length() > 2000) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "指导建议不能超过2000字");
        }
        // 先对申请行做“仍为 serving”的条件更新并加行锁，串行化同一申请的版本号计算；
        // 若仍出现唯一键冲突（例如并发写入），使用 FOR UPDATE 重新读取最新版本并重试。
        for (int attempt = 1; attempt <= GUIDANCE_SAVE_MAX_ATTEMPTS; attempt++) {
            LocalDateTime now = LocalDateTime.now();
            int locked = helpRequestMapper.update(null, new LambdaUpdateWrapper<HelpRequest>()
                    .eq(HelpRequest::getId, requestId)
                    .eq(HelpRequest::getStatus, "serving")
                    .set(HelpRequest::getUpdatedAt, now));
            if (locked == 0) {
                throw stateChanged("仅服务中的申请可以保存指导建议");
            }
            Guidance latest = guidanceMapper.selectOne(new LambdaQueryWrapper<Guidance>()
                    .eq(Guidance::getRequestId, requestId)
                    .orderByDesc(Guidance::getVersionNo)
                    .orderByDesc(Guidance::getId)
                    .last("LIMIT 1 FOR UPDATE"));
            int nextVersion = 1;
            if (latest != null) {
                int prev = latest.getVersionNo() == null ? 1 : latest.getVersionNo();
                nextVersion = prev + 1;
            }
            Guidance guidance = new Guidance();
            guidance.setRequestId(requestId);
            guidance.setTherapistId(therapist.getId());
            guidance.setVersionNo(nextVersion);
            guidance.setContent(text);
            guidance.setCreatedAt(now);
            guidance.setUpdatedAt(now);
            try {
                guidanceMapper.insert(guidance);
                Guidance saved = guidanceMapper.selectById(guidance.getId());
                Guidance out = saved == null ? guidance : saved;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", out.getId());
                m.put("requestId", requestId);
                m.put("versionNo", out.getVersionNo() == null ? nextVersion : out.getVersionNo());
                m.put("content", out.getContent());
                m.put("createdAt", out.getCreatedAt());
                m.put("updatedAt", out.getUpdatedAt() != null ? out.getUpdatedAt() : out.getCreatedAt());
                return m;
            } catch (DuplicateKeyException e) {
                if (attempt >= GUIDANCE_SAVE_MAX_ATTEMPTS) {
                    throw new BusinessException(ResultCode.CONFLICT.getCode(),
                            "指导建议版本保存冲突，请稍后重试");
                }
            }
        }
        throw new BusinessException(ResultCode.CONFLICT.getCode(), "指导建议版本保存冲突，请稍后重试");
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
        m.put("avatarUrl", user.getAvatarUrl());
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

    /** 仅返回当前有效（未撤销）的授权类型，并保持固定展示顺序 */
    private List<String> authTypesOf(Long requestId) {
        List<Authorization> rows = authorizationMapper.selectList(new LambdaQueryWrapper<Authorization>()
                .eq(Authorization::getRequestId, requestId));
        Set<String> active = new LinkedHashSet<>();
        active.add("basic");
        if (rows != null) {
            for (Authorization row : rows) {
                if (row.getAuthType() == null) {
                    continue;
                }
                if (row.getRevokedAt() == null) {
                    active.add(row.getAuthType());
                } else {
                    active.remove(row.getAuthType());
                }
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

    private String nameOf(Long userId) {
        User u = userMapper.selectById(userId);
        return u == null ? "" : u.getRealName();
    }

    private BusinessException stateChanged(String action) {
        return new BusinessException(ResultCode.CONFLICT.getCode(),
                "申请状态已变化，" + action + "，请刷新后重试");
    }

    /** 风险预警仅在对应来源记录类别（运动/不适）仍获授权时向康复师展示 */
    private boolean riskAlertAuthorized(RiskAlert alert, List<String> activeTypes) {
        if (alert == null) {
            return false;
        }
        if (RiskService.SOURCE_EXERCISE.equals(alert.getSourceType())) {
            return activeTypes.contains("exercise");
        }
        if (RiskService.SOURCE_DISCOMFORT.equals(alert.getSourceType())) {
            return activeTypes.contains("discomfort");
        }
        return true;
    }

    private Map<String, Object> requestMap(HelpRequest r) {
        return requestMap(r, null);
    }

    /** alert 为该申请关联的风险预警（普通求助为 null），用于申请列表的风险标识 */
    private Map<String, Object> requestMap(HelpRequest r, RiskAlert alert) {
        Patient patient = patientMapper.selectById(r.getPatientId());
        User pUser = patient == null ? null : userMapper.selectById(patient.getUserId());
        Therapist therapist = therapistMapper.selectById(r.getTherapistId());
        User tUser = therapist == null ? null : userMapper.selectById(therapist.getUserId());
        List<String> types = authTypesOf(r.getId());
        Guidance guidance = guidanceMapper.selectOne(new LambdaQueryWrapper<Guidance>()
                .eq(Guidance::getRequestId, r.getId())
                .orderByDesc(Guidance::getVersionNo)
                .orderByDesc(Guidance::getId)
                .last("LIMIT 1"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("patientId", r.getPatientId());
        m.put("patientName", pUser == null ? "未知患者" : pUser.getRealName());
        m.put("therapistId", r.getTherapistId());
        m.put("therapistName", tUser == null ? "未知康复师" : tUser.getRealName());
        m.put("description", r.getDescription());
        m.put("requestType", r.getRequestType() == null ? "other" : r.getRequestType());
        m.put("requestTypeText", BizConstants.requestTypeText(r.getRequestType() == null ? "other" : r.getRequestType()));
        m.put("urgency", r.getUrgency() == null ? "normal" : r.getUrgency());
        m.put("urgencyText", BizConstants.urgencyText(r.getUrgency() == null ? "normal" : r.getUrgency()));
        // 模块6：康复档案与关联阶段总结ID仅在服务中/完成后，且对应授权仍有效时返回；
        // 待处理/已拒绝/已撤回、未授权或已撤销 ai_summary 时均不暴露关联标识
        boolean authorized = RiskService.SERVED_REQUEST_STATUS.contains(r.getStatus());
        if (authorized && types.contains("ai_summary") && r.getSummaryId() != null) {
            m.put("summaryId", r.getSummaryId());
        }
        m.put("status", r.getStatus());
        m.put("statusText", BizConstants.statusText(r.getStatus()));
        m.put("statusHint", statusHint(r.getStatus()));
        m.put("rejectReason", r.getRejectReason());
        m.put("authTypes", types);
        m.put("authScope", BizConstants.joinAuthScope(types));
        m.put("authEditable", "pending".equals(r.getStatus()) || "serving".equals(r.getStatus()));
        m.put("authRuleText", AUTH_RULE_TEXT);
        boolean riskVisible = riskAlertAuthorized(alert, types);
        m.put("riskLevel", riskVisible ? alert.getRiskLevel() : null);
        m.put("riskLevelText", riskVisible ? BizConstants.riskLevelText(alert.getRiskLevel()) : null);
        if (riskVisible) {
            m.put("riskAlertId", alert.getId());
        }
        m.put("riskMessage", riskVisible ? alert.getMessage() : null);
        m.put("riskAlertStatus", riskVisible ? alert.getStatus() : null);
        m.put("createdAt", r.getCreatedAt());
        m.put("acceptedAt", r.getAcceptedAt());
        m.put("completedAt", r.getCompletedAt());
        m.put("withdrawnAt", r.getWithdrawnAt());
        m.put("guidance", guidance == null ? null : guidance.getContent());
        m.put("guidanceVersion", guidance == null ? null : (guidance.getVersionNo() == null ? 1 : guidance.getVersionNo()));
        m.put("guidanceUpdatedAt", guidance == null ? null
                : (guidance.getUpdatedAt() != null ? guidance.getUpdatedAt() : guidance.getCreatedAt()));
        // 模块6：康复档案仅在服务中/完成后向康复师展示摘要，待处理/已拒绝/已撤回申请不泄露档案信息
        m.put("rehabSummary", authorized ? rehabProfileSupport.rehabSummary(patient) : null);
        m.put("rehabCompleted", authorized && rehabProfileSupport.isCoreComplete(patient));
        return m;
    }

}
