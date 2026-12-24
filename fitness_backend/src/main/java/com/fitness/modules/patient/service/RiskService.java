package com.fitness.modules.patient.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fitness.common.BizConstants;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.DiscomfortRecord;
import com.fitness.entity.ExerciseRecord;
import com.fitness.entity.HelpRequest;
import com.fitness.entity.Patient;
import com.fitness.entity.RiskAlert;
import com.fitness.entity.Therapist;
import com.fitness.entity.User;
import com.fitness.mapper.DiscomfortRecordMapper;
import com.fitness.mapper.ExerciseRecordMapper;
import com.fitness.mapper.HelpRequestMapper;
import com.fitness.mapper.PatientMapper;
import com.fitness.mapper.RiskAlertMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.modules.patient.risk.RiskContext;
import com.fitness.modules.patient.risk.RiskDecision;
import com.fitness.modules.patient.risk.RiskRuleConfig;
import com.fitness.modules.patient.risk.RiskRules;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
// [冗余清理 2026-12-22] 未使用的 import，已注释：import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 模块4 风险预警服务（确定性规则，不使用大模型）。
 *
 * 去重与编辑规则：
 * - 同一来源记录（source_type + source_id）只保留一条预警：
 *   重复评估或编辑记录时更新原预警，不新增第二条；
 * - 新建低风险记录 -> 状态 no_action（无需处理），新建中/高风险 -> pending（待处理）；
 * - 编辑后风险等级与主规则均未变化：保留原状态、处理人与求助关联，只刷新说明与摘要；
 * - 编辑后变为低风险：状态改为 no_action，清空处理人/处理时间/处理备注（保留历史求助关联）；
 * - 编辑后仍为中/高风险但等级或主规则变化：
 *     原状态为 help_requested 时保留 help_requested（已求助，等待康复师处理）；
 *     其余情况重新置为 pending 并清空处理信息（需要重新关注）；
 * - 患者一键求助 -> help_requested；撤回或被拒绝 -> 回到 pending；
 *   关联求助完成 -> handled；康复师处理 -> handled；来源记录被软删除 -> closed。
 */
@Service
@RequiredArgsConstructor
public class RiskService {

    public static final String SOURCE_EXERCISE = "exercise";
    public static final String SOURCE_DISCOMFORT = "discomfort";

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_HELP_REQUESTED = "help_requested";
    public static final String STATUS_HANDLED = "handled";
    public static final String STATUS_NO_ACTION = "no_action";
    public static final String STATUS_CLOSED = "closed";

    /** 求助申请仍在进行中的状态（待受理/服务中），此时不允许对同一预警重复一键求助 */
    private static final Set<String> ACTIVE_REQUEST_STATUS = Set.of("pending", "serving");
    /** 康复师可查看患者数据的申请状态（与 TherapistService 的患者数据授权规则一致） */
    public static final Set<String> SERVED_REQUEST_STATUS = Set.of("serving", "completed");

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter SHORT_DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final RiskAlertMapper riskAlertMapper;
    private final PatientMapper patientMapper;
    private final TherapistMapper therapistMapper;
    private final UserMapper userMapper;
    private final HelpRequestMapper helpRequestMapper;
    private final ExerciseRecordMapper exerciseRecordMapper;
    private final DiscomfortRecordMapper discomfortRecordMapper;
    private final RehabRecordSupport support;

    // ================= 评估入口 =================

    /** 评估一条运动记录（无关联不适时使用），按 exercise + id 唯一更新预警 */
    public RiskAlert evaluateExercise(ExerciseRecord exercise) {
        LocalDateTime now = LocalDateTime.now();
        RiskContext ctx = new RiskContext();
        ctx.setExercise(toExerciseData(exercise));
        RiskDecision decision = RiskRules.evaluate(ctx);
        return upsert(exercise.getPatientId(), SOURCE_EXERCISE, exercise.getId(), decision,
                exerciseSummary(exercise), now);
    }

    /**
     * 评估一条不适记录（会同时带入其关联运动与历史不适记录）。
     * 一次打卡同时包含运动与不适时，以不适记录作为来源锚点，只生成一条预警；
     * 后续编辑该不适或关联运动时都会重新评估并更新这一条预警。
     */
    public RiskAlert evaluateDiscomfort(DiscomfortRecord discomfort) {
        LocalDateTime now = LocalDateTime.now();
        RiskContext ctx = new RiskContext();
        ctx.setDiscomfort(toDiscomfortData(discomfort));
        if (discomfort.getExerciseRecordId() != null) {
            ExerciseRecord linked = exerciseRecordMapper.selectById(discomfort.getExerciseRecordId());
            if (linked != null && Objects.equals(linked.getPatientId(), discomfort.getPatientId())) {
                ctx.setExercise(toExerciseData(linked));
            }
        }
        List<DiscomfortRecord> all = discomfortRecordMapper.selectList(
                new LambdaQueryWrapper<DiscomfortRecord>()
                        .eq(DiscomfortRecord::getPatientId, discomfort.getPatientId()));
        List<RiskContext.DiscomfortData> history = new ArrayList<>();
        if (all != null) {
            for (DiscomfortRecord r : all) {
                if (r.getId() != null && r.getId().equals(discomfort.getId())) {
                    continue;
                }
                history.add(toDiscomfortData(r));
            }
        }
        ctx.setHistory(history);
        RiskDecision decision = RiskRules.evaluate(ctx);
        return upsert(discomfort.getPatientId(), SOURCE_DISCOMFORT, discomfort.getId(), decision,
                discomfortSummary(discomfort), now);
    }

    /**
     * 新增或更新同一来源记录的唯一预警（package-private 便于单元测试直接验证去重与状态流转）。
     */
    RiskAlert upsert(Long patientId, String sourceType, Long sourceId, RiskDecision decision,
                     String sourceSummary, LocalDateTime now) {
        RiskAlert existing = riskAlertMapper.selectOne(new LambdaQueryWrapper<RiskAlert>()
                .eq(RiskAlert::getSourceType, sourceType)
                .eq(RiskAlert::getSourceId, sourceId)
                .last("LIMIT 1"));
        if (existing == null) {
            RiskAlert alert = new RiskAlert();
            alert.setPatientId(patientId);
            alert.setSourceType(sourceType);
            alert.setSourceId(sourceId);
            alert.setRiskLevel(decision.getRiskLevel());
            alert.setRuleCode(decision.getRuleCode());
            alert.setMessage(decision.getMessage());
            alert.setSuggestion(decision.getSuggestion());
            alert.setStatus(RiskRuleConfig.LEVEL_LOW.equals(decision.getRiskLevel())
                    ? STATUS_NO_ACTION : STATUS_PENDING);
            alert.setSourceSummary(sourceSummary);
            alert.setCreatedAt(now);
            alert.setUpdatedAt(now);
            riskAlertMapper.insert(alert);
            return alert;
        }
        boolean changed = !Objects.equals(existing.getRiskLevel(), decision.getRiskLevel())
                || !Objects.equals(existing.getRuleCode(), decision.getRuleCode());
        if (changed) {
            applyStatusOnChange(existing, decision.getRiskLevel());
        }
        existing.setPatientId(patientId);
        existing.setRiskLevel(decision.getRiskLevel());
        existing.setRuleCode(decision.getRuleCode());
        existing.setMessage(decision.getMessage());
        existing.setSuggestion(decision.getSuggestion());
        existing.setSourceSummary(sourceSummary);
        existing.setUpdatedAt(now);
        // 使用 UpdateWrapper 显式 set 可空字段，确保状态回退时能清空处理人/处理时间/备注
        riskAlertMapper.update(null, new LambdaUpdateWrapper<RiskAlert>()
                .eq(RiskAlert::getId, existing.getId())
                .set(RiskAlert::getPatientId, patientId)
                .set(RiskAlert::getRiskLevel, existing.getRiskLevel())
                .set(RiskAlert::getRuleCode, existing.getRuleCode())
                .set(RiskAlert::getMessage, existing.getMessage())
                .set(RiskAlert::getSuggestion, existing.getSuggestion())
                .set(RiskAlert::getStatus, existing.getStatus())
                .set(RiskAlert::getHandledBy, existing.getHandledBy())
                .set(RiskAlert::getHandledAt, existing.getHandledAt())
                .set(RiskAlert::getHandleNote, existing.getHandleNote())
                .set(RiskAlert::getHelpRequestId, existing.getHelpRequestId())
                .set(RiskAlert::getSourceSummary, existing.getSourceSummary())
                .set(RiskAlert::getUpdatedAt, existing.getUpdatedAt()));
        return existing;
    }

    private void applyStatusOnChange(RiskAlert alert, String newLevel) {
        if (RiskRuleConfig.LEVEL_LOW.equals(newLevel)) {
            alert.setStatus(STATUS_NO_ACTION);
            alert.setHandledBy(null);
            alert.setHandledAt(null);
            alert.setHandleNote(null);
            return;
        }
        if (STATUS_HELP_REQUESTED.equals(alert.getStatus())) {
            // 已发起求助，等待康复师处理：保留求助关联与状态
            return;
        }
        if (hasActiveHelpRequest(alert)) {
            // 降为低风险后又升回中高风险：原求助仍在等待/服务中，不能回到“待处理”，
            // 否则患者会在同一来源记录上重复发起一键求助
            alert.setStatus(STATUS_HELP_REQUESTED);
            return;
        }
        alert.setStatus(STATUS_PENDING);
        alert.setHelpRequestId(null);
        alert.setHandledBy(null);
        alert.setHandledAt(null);
        alert.setHandleNote(null);
    }

    /** 预警关联的求助申请是否仍处于待受理/服务中（撤回或拒绝时关联会被清空） */
    private boolean hasActiveHelpRequest(RiskAlert alert) {
        if (alert.getHelpRequestId() == null) {
            return false;
        }
        HelpRequest request = helpRequestMapper.selectById(alert.getHelpRequestId());
        if (request == null) {
            return false;
        }
        return ACTIVE_REQUEST_STATUS.contains(request.getStatus());
    }

    /** 来源记录被软删除时关闭对应预警，不再出现在首页与康复师待处理列表 */
    public void closeBySource(Long patientId, String sourceType, Long sourceId) {
        if (sourceType == null || sourceId == null) {
            return;
        }
        RiskAlert alert = riskAlertMapper.selectOne(new LambdaQueryWrapper<RiskAlert>()
                .eq(RiskAlert::getPatientId, patientId)
                .eq(RiskAlert::getSourceType, sourceType)
                .eq(RiskAlert::getSourceId, sourceId)
                .last("LIMIT 1"));
        if (alert == null || STATUS_CLOSED.equals(alert.getStatus())) {
            return;
        }
        riskAlertMapper.update(null, new LambdaUpdateWrapper<RiskAlert>()
                .eq(RiskAlert::getId, alert.getId())
                .set(RiskAlert::getStatus, STATUS_CLOSED)
                .set(RiskAlert::getUpdatedAt, LocalDateTime.now()));
    }

    /**
     * 运动记录新增/编辑后的统一评估入口：
     * - 该运动没有关联（未删除）不适记录时，评估运动本身，预警锚点为 (exercise, 运动ID)；
     * - 存在关联不适记录时（例如今日打卡同时提交了运动与不适），不另建运动预警，
     *   而是重新评估每一条关联不适（规则上下文会自动带入该运动的最新训练前后疼痛等信息），
     *   避免同一次打卡生成两条重复预警；返回其中风险等级最高的一条。
     */
    public RiskAlert evaluateExerciseRecord(ExerciseRecord exercise) {
        if (exercise == null || exercise.getId() == null) {
            return null;
        }
        List<DiscomfortRecord> linked = discomfortRecordMapper.selectList(
                new LambdaQueryWrapper<DiscomfortRecord>()
                        .eq(DiscomfortRecord::getPatientId, exercise.getPatientId())
                        .eq(DiscomfortRecord::getExerciseRecordId, exercise.getId())
                        .orderByDesc(DiscomfortRecord::getId));
        if (linked == null || linked.isEmpty()) {
            return evaluateExercise(exercise);
        }
        RiskAlert best = null;
        for (DiscomfortRecord d : linked) {
            RiskAlert alert = evaluateDiscomfort(d);
            if (best == null || levelRank(alert.getRiskLevel()) < levelRank(best.getRiskLevel())) {
                best = alert;
            }
        }
        return best;
    }

    /** 删除运动记录前调用：关闭运动本身及其关联不适记录（随后会被一并软删除）的预警 */
    public void closeByExerciseDeletion(Long patientId, Long exerciseId) {
        if (patientId == null || exerciseId == null) {
            return;
        }
        List<DiscomfortRecord> linked = discomfortRecordMapper.selectList(
                new LambdaQueryWrapper<DiscomfortRecord>()
                        .eq(DiscomfortRecord::getPatientId, patientId)
                        .eq(DiscomfortRecord::getExerciseRecordId, exerciseId));
        closeBySource(patientId, SOURCE_EXERCISE, exerciseId);
        if (linked != null) {
            for (DiscomfortRecord d : linked) {
                closeBySource(patientId, SOURCE_DISCOMFORT, d.getId());
            }
        }
    }

    /**
     * 删除不适记录后调用：关闭该不适记录的预警；
     * 若其关联的运动记录仍存在，则重新评估该运动（运动本身可能仍带有训练后高疼痛等风险）。
     */
    public void closeByDiscomfortDeletion(DiscomfortRecord discomfort) {
        if (discomfort == null || discomfort.getId() == null) {
            return;
        }
        closeBySource(discomfort.getPatientId(), SOURCE_DISCOMFORT, discomfort.getId());
        if (discomfort.getExerciseRecordId() != null) {
            ExerciseRecord linked = exerciseRecordMapper.selectById(discomfort.getExerciseRecordId());
            if (linked != null && Objects.equals(linked.getPatientId(), discomfort.getPatientId())) {
                evaluateExercise(linked);
            }
        }
    }

    /** 当前患者全部预警索引，key 为 sourceType:sourceId，供记录台账附加风险标记 */
    public Map<String, RiskAlert> alertIndex(Long patientId) {
        Map<String, RiskAlert> index = new LinkedHashMap<>();
        if (patientId == null) {
            return index;
        }
        List<RiskAlert> list = riskAlertMapper.selectList(new LambdaQueryWrapper<RiskAlert>()
                .eq(RiskAlert::getPatientId, patientId));
        if (list != null) {
            for (RiskAlert a : list) {
                index.put(a.getSourceType() + ":" + a.getSourceId(), a);
            }
        }
        return index;
    }

    /** 风险等级排序权重：高风险 0、中风险 1、低风险 2，未知 3 */
    public static int levelRank(String level) {
        if (RiskRuleConfig.LEVEL_HIGH.equals(level)) {
            return 0;
        }
        if (RiskRuleConfig.LEVEL_MEDIUM.equals(level)) {
            return 1;
        }
        if (RiskRuleConfig.LEVEL_LOW.equals(level)) {
            return 2;
        }
        return 3;
    }

    // ================= 一键求助联动 =================

    /** 校验预警属于该患者且当前可发起一键求助；不满足时抛出业务异常 */
    public RiskAlert requireHelpableAlert(Long patientId, Long alertId) {
        RiskAlert alert = alertId == null ? null : riskAlertMapper.selectById(alertId);
        if (alert == null || !Objects.equals(alert.getPatientId(), patientId)) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "风险预警不存在");
        }
        if (RiskRuleConfig.LEVEL_LOW.equals(alert.getRiskLevel())
                || STATUS_NO_ACTION.equals(alert.getStatus())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "该记录为低风险提示，无需一键求助");
        }
        if (STATUS_CLOSED.equals(alert.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "来源记录已删除，该风险预警已关闭");
        }
        if (STATUS_HANDLED.equals(alert.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "该风险预警已处理，无需重复求助");
        }
        if (STATUS_HELP_REQUESTED.equals(alert.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "该风险预警已发起求助，请勿重复提交");
        }
        if (hasActiveHelpRequest(alert)) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "该记录已发起求助且仍在处理中，请勿重复求助");
        }
        if (!STATUS_PENDING.equals(alert.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "当前风险预警状态不可发起求助");
        }
        return alert;
    }

    public void markHelpRequested(RiskAlert alert, Long helpRequestId, LocalDateTime now) {
        int rows = riskAlertMapper.update(null, new LambdaUpdateWrapper<RiskAlert>()
                .eq(RiskAlert::getId, alert.getId())
                .eq(RiskAlert::getStatus, STATUS_PENDING)
                .set(RiskAlert::getStatus, STATUS_HELP_REQUESTED)
                .set(RiskAlert::getHelpRequestId, helpRequestId)
                .set(RiskAlert::getUpdatedAt, now));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "风险预警状态已变化，请刷新后重试");
        }
    }

    /** 求助申请被撤回/拒绝：关联预警从“已求助”回到“待处理” */
    public void revertHelpRequest(Long helpRequestId) {
        if (helpRequestId == null) {
            return;
        }
        RiskAlert alert = riskAlertMapper.selectOne(new LambdaQueryWrapper<RiskAlert>()
                .eq(RiskAlert::getHelpRequestId, helpRequestId)
                .eq(RiskAlert::getStatus, STATUS_HELP_REQUESTED)
                .last("LIMIT 1"));
        if (alert == null) {
            return;
        }
        riskAlertMapper.update(null, new LambdaUpdateWrapper<RiskAlert>()
                .eq(RiskAlert::getId, alert.getId())
                .set(RiskAlert::getStatus, STATUS_PENDING)
                .set(RiskAlert::getHelpRequestId, null)
                .set(RiskAlert::getUpdatedAt, LocalDateTime.now()));
    }

    /** 关联求助申请完成：预警自动标记为已处理 */
    public void completeHelpRequest(Long helpRequestId, Long handledByUserId) {
        if (helpRequestId == null) {
            return;
        }
        RiskAlert alert = riskAlertMapper.selectOne(new LambdaQueryWrapper<RiskAlert>()
                .eq(RiskAlert::getHelpRequestId, helpRequestId)
                .eq(RiskAlert::getStatus, STATUS_HELP_REQUESTED)
                .last("LIMIT 1"));
        if (alert == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        riskAlertMapper.update(null, new LambdaUpdateWrapper<RiskAlert>()
                .eq(RiskAlert::getId, alert.getId())
                .set(RiskAlert::getStatus, STATUS_HANDLED)
                .set(RiskAlert::getHandledBy, handledByUserId)
                .set(RiskAlert::getHandledAt, now)
                .set(RiskAlert::getHandleNote, "关联求助申请已完成")
                .set(RiskAlert::getUpdatedAt, now));
    }

    // ================= 患者端查询 =================

    /** 患者首页：当前未处理的中高风险预警（待处理 + 已求助），高风险优先再按提交时间倒序 */
    public List<Map<String, Object>> patientActiveAlerts(Long userId) {
        Patient patient = requirePatient(userId);
        List<RiskAlert> list = riskAlertMapper.selectList(new LambdaQueryWrapper<RiskAlert>()
                .eq(RiskAlert::getPatientId, patient.getId())
                .in(RiskAlert::getRiskLevel, RiskRuleConfig.LEVEL_MEDIUM, RiskRuleConfig.LEVEL_HIGH)
                .in(RiskAlert::getStatus, STATUS_PENDING, STATUS_HELP_REQUESTED));
        sortByPriority(list);
        return list.stream().map(a -> alertMap(a, false)).collect(Collectors.toList());
    }

    /** 一键求助草稿：自动带入风险原因、建议与最近记录信息，并返回可选择的康复师 */
    public Map<String, Object> patientHelpDraft(Long userId, Long alertId) {
        Patient patient = requirePatient(userId);
        RiskAlert alert = requireHelpableAlert(patient.getId(), alertId);
        List<Map<String, Object>> recent = recentRecords(patient.getId());
        String draft = buildHelpDescription(alert, recent);
        List<Map<String, Object>> therapists = therapistOptions(patient.getId());
        Long suggested = null;
        for (Map<String, Object> t : therapists) {
            if (!Boolean.TRUE.equals(t.get("hasActiveRequest"))) {
                suggested = (Long) t.get("id");
                break;
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("alertId", alert.getId());
        result.put("riskLevel", alert.getRiskLevel());
        result.put("riskLevelText", BizConstants.riskLevelText(alert.getRiskLevel()));
        result.put("ruleCode", alert.getRuleCode());
        result.put("riskMessage", alert.getMessage());
        result.put("suggestion", alert.getSuggestion());
        result.put("sourceSummary", alert.getSourceSummary());
        result.put("status", alert.getStatus());
        result.put("statusText", BizConstants.riskStatusText(alert.getStatus()));
        result.put("recentRecords", recent);
        result.put("descriptionDraft", draft);
        result.put("therapists", therapists);
        result.put("suggestedTherapistId", suggested);
        return result;
    }

    // ================= 康复师端查询与处理 =================

    /**
     * 康复师风险预警列表（仅本人求助申请关联的预警）：
     * - 患者尚未一键求助的 pending 预警只提醒患者本人，不进入所有康复师的公共池；
     * - open / help_requested：已求助待跟进；handled：已处理；all：已求助 + 已处理；
     * - 排序固定为：高风险优先，其次中风险；同一等级按提交时间（created_at）倒序，再按 id 倒序。
     */
    public List<Map<String, Object>> therapistAlerts(Long therapistUserId, String status) {
        Therapist therapist = requireTherapist(therapistUserId);
        List<Long> requestIds = ownRequestIds(therapist.getId());
        if (requestIds.isEmpty()) {
            return new ArrayList<>();
        }
        String s = status == null || status.isBlank() ? "open" : status.trim().toLowerCase();
        LambdaQueryWrapper<RiskAlert> qw = new LambdaQueryWrapper<RiskAlert>()
                .in(RiskAlert::getHelpRequestId, requestIds)
                .in(RiskAlert::getRiskLevel, RiskRuleConfig.LEVEL_MEDIUM, RiskRuleConfig.LEVEL_HIGH);
        if ("open".equals(s) || STATUS_HELP_REQUESTED.equals(s)) {
            qw.eq(RiskAlert::getStatus, STATUS_HELP_REQUESTED);
        } else if (STATUS_HANDLED.equals(s)) {
            qw.eq(RiskAlert::getStatus, STATUS_HANDLED);
        } else if ("all".equals(s)) {
            qw.in(RiskAlert::getStatus, STATUS_HELP_REQUESTED, STATUS_HANDLED);
        } else {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "仅支持按已求助/已处理筛选本人关联的风险预警");
        }
        List<RiskAlert> list = riskAlertMapper.selectList(qw);
        sortByPriority(list);
        Map<Long, String> nameCache = new HashMap<>();
        return list.stream().map(a -> alertMap(a, true, nameCache)).collect(Collectors.toList());
    }

    /** 康复师端：本人求助申请关联的中高风险患者汇总（按待跟进风险数量与最新时间排序） */
    public List<Map<String, Object>> therapistRiskPatients(Long therapistUserId) {
        Therapist therapist = requireTherapist(therapistUserId);
        List<Long> requestIds = ownRequestIds(therapist.getId());
        if (requestIds.isEmpty()) {
            return new ArrayList<>();
        }
        List<RiskAlert> all = riskAlertMapper.selectList(new LambdaQueryWrapper<RiskAlert>()
                .in(RiskAlert::getHelpRequestId, requestIds)
                .in(RiskAlert::getRiskLevel, RiskRuleConfig.LEVEL_MEDIUM, RiskRuleConfig.LEVEL_HIGH));
        Map<Long, List<RiskAlert>> grouped = new LinkedHashMap<>();
        for (RiskAlert a : all) {
            grouped.computeIfAbsent(a.getPatientId(), k -> new ArrayList<>()).add(a);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<Long, List<RiskAlert>> entry : grouped.entrySet()) {
            List<RiskAlert> list = entry.getValue();
            int openHigh = 0;
            int openMedium = 0;
            int handled = 0;
            RiskAlert latest = null;
            for (RiskAlert a : list) {
                if (STATUS_HELP_REQUESTED.equals(a.getStatus())) {
                    if (RiskRuleConfig.LEVEL_HIGH.equals(a.getRiskLevel())) {
                        openHigh++;
                    } else {
                        openMedium++;
                    }
                } else if (STATUS_HANDLED.equals(a.getStatus())) {
                    handled++;
                }
                if (latest == null || compareCreatedDesc(a, latest) < 0) {
                    latest = a;
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("patientId", entry.getKey());
            m.put("patientName", patientName(entry.getKey()));
            m.put("openHigh", openHigh);
            m.put("openMedium", openMedium);
            m.put("handled", handled);
            m.put("openAlerts", openHigh + openMedium);
            m.put("totalAlerts", list.size());
            m.put("latestRiskLevel", latest == null ? null : latest.getRiskLevel());
            m.put("latestRiskLevelText", latest == null ? "" : BizConstants.riskLevelText(latest.getRiskLevel()));
            m.put("latestRiskMessage", latest == null ? null : latest.getMessage());
            m.put("latestCreatedAt", latest == null ? null : latest.getCreatedAt());
            result.add(m);
        }
        result.sort((a, b) -> {
            int c = Integer.compare((int) b.get("openAlerts"), (int) a.get("openAlerts"));
            if (c != 0) return c;
            c = Integer.compare((int) b.get("openHigh"), (int) a.get("openHigh"));
            if (c != 0) return c;
            LocalDateTime ta = (LocalDateTime) a.get("latestCreatedAt");
            LocalDateTime tb = (LocalDateTime) b.get("latestCreatedAt");
            if (ta == null && tb == null) return 0;
            if (ta == null) return 1;
            if (tb == null) return -1;
            return tb.compareTo(ta);
        });
        return result;
    }

    /**
     * 患者风险历史（按提交时间倒序，含低/中/高全部等级）。
     * 调用方（TherapistService）必须先校验“康复师—患者服务关系”与本次授权范围，
     * 这里只按已授权的来源类型过滤，不自行扩大授权。
     */
    public Map<String, Object> patientRiskHistory(Long patientId, Collection<String> sourceTypes) {
        return patientRiskHistory(patientId, sourceTypes, null, null);
    }

    /**
     * 模块6（方案A）：按“有效授权 + 可见时间窗口 [from, to]”返回风险历史，
     * 其中 from = 申请提交前30天、to = 完成时间或当前；服务完成后不返回完成后新增的预警。
     */
    public Map<String, Object> patientRiskHistory(Long patientId, Collection<String> sourceTypes,
                                                  LocalDateTime from, LocalDateTime to) {
        List<Map<String, Object>> alerts = new ArrayList<>();
        if (patientId != null && sourceTypes != null && !sourceTypes.isEmpty()) {
            LambdaQueryWrapper<RiskAlert> qw = new LambdaQueryWrapper<RiskAlert>()
                    .eq(RiskAlert::getPatientId, patientId)
                    .in(RiskAlert::getSourceType, sourceTypes);
            if (from != null) {
                qw.ge(RiskAlert::getCreatedAt, from);
            }
            if (to != null) {
                qw.le(RiskAlert::getCreatedAt, to);
            }
            List<RiskAlert> list = riskAlertMapper.selectList(qw);
            if (list != null) {
                list.sort(RiskService::compareCreatedDesc);
                alerts = list.stream().map(a -> alertMap(a, false)).collect(Collectors.toList());
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("patientId", patientId);
        result.put("patientName", patientName(patientId));
        result.put("total", alerts.size());
        result.put("alerts", alerts);
        return result;
    }

    /** 指定时间范围内创建的预警（阶段总结按统计周期汇总风险事件，排除软删除来源由状态 closed 体现） */
    public List<RiskAlert> alertsCreatedBetween(Long patientId, LocalDateTime start, LocalDateTime end) {
        if (patientId == null || start == null || end == null) {
            return new ArrayList<>();
        }
        List<RiskAlert> list = riskAlertMapper.selectList(new LambdaQueryWrapper<RiskAlert>()
                .eq(RiskAlert::getPatientId, patientId)
                .ge(RiskAlert::getCreatedAt, start)
                .le(RiskAlert::getCreatedAt, end));
        return list == null ? new ArrayList<>() : list;
    }

    /**
     * 查询患者全部风险预警（不限预警生成时间）。
     * 阶段总结按来源记录（运动日期 / 不适发生时间）筛选本周期预警时使用，避免补记旧记录、
     * 编辑旧记录升风险或预警跨天生成导致记录数与风险事件数口径不一致。
     */
    public List<RiskAlert> alertsByPatient(Long patientId) {
        if (patientId == null) {
            return new ArrayList<>();
        }
        List<RiskAlert> list = riskAlertMapper.selectList(new LambdaQueryWrapper<RiskAlert>()
                .eq(RiskAlert::getPatientId, patientId));
        return list == null ? new ArrayList<>() : list;
    }

    /** 模块6：按患者与预警ID查询（仅允许患者本人查看关联的风险摘要） */
    public RiskAlert alertById(Long patientId, Long alertId) {
        if (patientId == null || alertId == null) {
            return null;
        }
        RiskAlert alert = riskAlertMapper.selectById(alertId);
        if (alert == null || !Objects.equals(alert.getPatientId(), patientId)) {
            return null;
        }
        return alert;
    }

    /** 批量查询求助申请关联的风险预警（用于康复师申请列表的风险标识，避免逐行查询） */
    public Map<Long, RiskAlert> alertsByHelpRequests(Collection<Long> helpRequestIds) {
        Map<Long, RiskAlert> index = new HashMap<>();
        if (helpRequestIds == null || helpRequestIds.isEmpty()) {
            return index;
        }
        List<RiskAlert> list = riskAlertMapper.selectList(new LambdaQueryWrapper<RiskAlert>()
                .in(RiskAlert::getHelpRequestId, helpRequestIds));
        for (RiskAlert a : list) {
            index.putIfAbsent(a.getHelpRequestId(), a);
        }
        return index;
    }

    /** 当前康复师的求助申请ID集合，风险预警可见范围只允许落在这些申请上 */
    private List<Long> ownRequestIds(Long therapistId) {
        return helpRequestMapper.selectList(new LambdaQueryWrapper<HelpRequest>()
                        .select(HelpRequest::getId)
                        .eq(HelpRequest::getTherapistId, therapistId)).stream()
                .map(HelpRequest::getId)
                .collect(Collectors.toList());
    }

    // ================= 内部辅助 =================

    private void sortByPriority(List<RiskAlert> list) {
        list.sort((a, b) -> {
            int c = Integer.compare(levelRank(a.getRiskLevel()), levelRank(b.getRiskLevel()));
            if (c != 0) {
                return c;
            }
            c = compareCreatedDesc(a, b);
            if (c != 0) {
                return c;
            }
            return Long.compare(b.getId() == null ? 0L : b.getId(), a.getId() == null ? 0L : a.getId());
        });
    }

    /** 提交时间倒序；null 排在后面 */
    private static int compareCreatedDesc(RiskAlert a, RiskAlert b) {
        LocalDateTime ta = a.getCreatedAt();
        LocalDateTime tb = b.getCreatedAt();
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

    private Map<String, Object> alertMap(RiskAlert a, boolean includePatient) {
        return alertMap(a, includePatient, new HashMap<>());
    }

    private Map<String, Object> alertMap(RiskAlert a, boolean includePatient, Map<Long, String> nameCache) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("patientId", a.getPatientId());
        if (includePatient) {
            m.put("patientName", nameCache.computeIfAbsent(a.getPatientId(), this::patientName));
        }
        m.put("sourceType", a.getSourceType());
        m.put("sourceTypeText", BizConstants.riskSourceText(a.getSourceType()));
        m.put("sourceId", a.getSourceId());
        m.put("sourceSummary", a.getSourceSummary());
        m.put("riskLevel", a.getRiskLevel());
        m.put("riskLevelText", BizConstants.riskLevelText(a.getRiskLevel()));
        m.put("ruleCode", a.getRuleCode());
        m.put("riskMessage", a.getMessage());
        m.put("message", a.getMessage());
        m.put("suggestion", a.getSuggestion());
        m.put("status", a.getStatus());
        m.put("statusText", BizConstants.riskStatusText(a.getStatus()));
        m.put("handledBy", a.getHandledBy());
        m.put("handledByName", a.getHandledBy() == null ? null : userName(a.getHandledBy()));
        m.put("handledAt", a.getHandledAt());
        m.put("handleNote", a.getHandleNote());
        m.put("helpRequestId", a.getHelpRequestId());
        String helpStatus = null;
        if (a.getHelpRequestId() != null) {
            HelpRequest hr = helpRequestMapper.selectById(a.getHelpRequestId());
            if (hr != null) {
                helpStatus = hr.getStatus();
            }
        }
        m.put("helpRequestStatus", helpStatus);
        m.put("helpRequestStatusText", helpStatus == null ? null : BizConstants.statusText(helpStatus));
        m.put("createdAt", a.getCreatedAt());
        m.put("updatedAt", a.getUpdatedAt());
        return m;
    }

    private String patientName(Long patientId) {
        Patient p = patientId == null ? null : patientMapper.selectById(patientId);
        if (p == null) {
            return "未知患者";
        }
        String name = userName(p.getUserId());
        return name == null ? "未知患者" : name;
    }

    private String userName(Long userId) {
        User u = userId == null ? null : userMapper.selectById(userId);
        if (u == null) {
            return null;
        }
        return u.getRealName() == null ? u.getUsername() : u.getRealName();
    }

    private Patient requirePatient(Long userId) {
        Patient p = patientMapper.selectOne(new LambdaQueryWrapper<Patient>().eq(Patient::getUserId, userId));
        if (p == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "患者档案不存在");
        }
        return p;
    }

    private Therapist requireTherapist(Long userId) {
        Therapist t = therapistMapper.selectOne(new LambdaQueryWrapper<Therapist>().eq(Therapist::getUserId, userId));
        if (t == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "康复师档案不存在");
        }
        if (!"approved".equals(t.getAuditStatus())) {
            throw new BusinessException(ResultCode.AUDIT_NOT_PASSED);
        }
        return t;
    }

    // ---------- 记录 -> 规则上下文 ----------

    private RiskContext.ExerciseData toExerciseData(ExerciseRecord e) {
        RiskContext.ExerciseData d = new RiskContext.ExerciseData();
        d.setId(e.getId());
        d.setExerciseDate(e.getExerciseDate());
        d.setExerciseType(support.exerciseDisplay(e));
        d.setDuration(e.getDuration());
        d.setIntensity(e.getIntensity());
        d.setPainBefore(e.getPainBefore());
        d.setPainAfter(e.getPainAfter());
        d.setCompletionStatus(e.getCompletionStatus());
        d.setStopReason(e.getStopReason());
        return d;
    }

    private RiskContext.DiscomfortData toDiscomfortData(DiscomfortRecord r) {
        RiskContext.DiscomfortData d = new RiskContext.DiscomfortData();
        d.setId(r.getId());
        String code = trimToNull(r.getBodyPartCode());
        if (code == null) {
            code = support.inferBodyPartCode(r.getBodyPart());
        }
        d.setBodyPartCode(code);
        d.setBodyPartText(support.bodyPartDisplay(r));
        d.setSymptomType(r.getSymptomType());
        d.setSymptomTypeText(support.textOf(RehabRecordSupport.DICT_SYMPTOM, r.getSymptomType()));
        d.setSeverity(RiskRuleConfig.normalizeSeverity(r.getSeverity()));
        d.setPainScore(r.getPainScore());
        LocalDateTime time = r.getOccurTime() != null ? r.getOccurTime() : r.getCreatedAt();
        d.setOccurTime(time);
        d.setDescription(r.getDescription());
        return d;
    }

    // ---------- 来源摘要与求助草稿 ----------

    private String exerciseSummary(ExerciseRecord e) {
        StringBuilder sb = new StringBuilder("运动：");
        sb.append(support.exerciseDisplay(e));
        if (e.getExerciseDate() != null) {
            sb.append("（").append(e.getExerciseDate()).append("）");
        }
        if (e.getDuration() != null) {
            sb.append("，").append(e.getDuration()).append(" 分钟");
        }
        String intensityText = support.textOf(RehabRecordSupport.DICT_INTENSITY, e.getIntensity());
        if (intensityText != null) {
            sb.append("，").append(intensityText);
        }
        if (e.getPainBefore() != null || e.getPainAfter() != null) {
            sb.append("，训练前后疼痛 ")
                    .append(e.getPainBefore() == null ? "未记录" : e.getPainBefore())
                    .append("→")
                    .append(e.getPainAfter() == null ? "未记录" : e.getPainAfter());
        }
        String completionText = support.textOf(RehabRecordSupport.DICT_COMPLETION, e.getCompletionStatus());
        if (completionText != null) {
            sb.append("，").append(completionText);
        }
        if (e.getStopReason() != null) {
            sb.append("，停止原因：").append(truncate(e.getStopReason(), 60));
        }
        return sb.toString();
    }

    private String discomfortSummary(DiscomfortRecord d) {
        StringBuilder sb = new StringBuilder("不适：");
        sb.append(support.bodyPartDisplay(d));
        String symptom = support.textOf(RehabRecordSupport.DICT_SYMPTOM, d.getSymptomType());
        if (symptom != null) {
            sb.append("·").append(symptom);
        }
        if (d.getOccurTime() != null) {
            sb.append("（").append(d.getOccurTime().format(SHORT_DATETIME_FMT)).append("）");
        }
        String sev = support.textOf(RehabRecordSupport.DICT_SEVERITY,
                RiskRuleConfig.normalizeSeverity(d.getSeverity()));
        if (sev != null) {
            sb.append("，程度").append(sev);
        }
        if (d.getPainScore() != null) {
            sb.append("，疼痛 ").append(d.getPainScore()).append("/10");
        }
        if (d.getDescription() != null) {
            sb.append("，描述：").append(truncate(d.getDescription(), 80));
        }
        return sb.toString();
    }

    private List<Map<String, Object>> recentRecords(Long patientId) {
        List<RecordBrief> briefs = new ArrayList<>();
        List<ExerciseRecord> exercises = exerciseRecordMapper.selectList(new LambdaQueryWrapper<ExerciseRecord>()
                .eq(ExerciseRecord::getPatientId, patientId)
                .orderByDesc(ExerciseRecord::getExerciseDate)
                .orderByDesc(ExerciseRecord::getId)
                .last("LIMIT 5"));
        if (exercises != null) {
            for (ExerciseRecord e : exercises) {
                RecordBrief b = new RecordBrief();
                b.recordType = SOURCE_EXERCISE;
                LocalDate date = e.getExerciseDate();
                b.sortTime = date != null ? date.atStartOfDay() : e.getCreatedAt();
                b.timeText = date != null ? date.format(DATE_FMT)
                        : (e.getCreatedAt() == null ? "" : e.getCreatedAt().format(DATE_FMT));
                b.summary = exerciseSummary(e);
                briefs.add(b);
            }
        }
        List<DiscomfortRecord> discomforts = discomfortRecordMapper.selectList(
                new LambdaQueryWrapper<DiscomfortRecord>()
                        .eq(DiscomfortRecord::getPatientId, patientId)
                        .orderByDesc(DiscomfortRecord::getOccurTime)
                        .orderByDesc(DiscomfortRecord::getId)
                        .last("LIMIT 5"));
        if (discomforts != null) {
            for (DiscomfortRecord d : discomforts) {
                RecordBrief b = new RecordBrief();
                b.recordType = SOURCE_DISCOMFORT;
                LocalDateTime time = d.getOccurTime() != null ? d.getOccurTime() : d.getCreatedAt();
                b.sortTime = time;
                b.timeText = time == null ? "" : time.format(SHORT_DATETIME_FMT);
                b.summary = discomfortSummary(d);
                briefs.add(b);
            }
        }
        briefs.sort((a, b) -> {
            if (a.sortTime == null && b.sortTime == null) return 0;
            if (a.sortTime == null) return 1;
            if (b.sortTime == null) return -1;
            return b.sortTime.compareTo(a.sortTime);
        });
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < briefs.size() && i < 4; i++) {
            RecordBrief b = briefs.get(i);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("recordType", b.recordType);
            m.put("recordTypeText", BizConstants.riskSourceText(b.recordType));
            m.put("time", b.timeText);
            m.put("summary", b.summary);
            result.add(m);
        }
        return result;
    }

    private String buildHelpDescription(RiskAlert alert, List<Map<String, Object>> recent) {
        StringBuilder sb = new StringBuilder();
        sb.append("【风险提示】").append(BizConstants.riskLevelText(alert.getRiskLevel()))
                .append("：").append(alert.getMessage()).append("\n");
        sb.append("【下一步建议】").append(alert.getSuggestion()).append("\n");
        if (alert.getSourceSummary() != null) {
            sb.append("【关联记录】").append(alert.getSourceSummary()).append("\n");
        }
        if (recent != null && !recent.isEmpty()) {
            sb.append("【最近记录】\n");
            int idx = 1;
            for (Map<String, Object> r : recent) {
                sb.append(idx++).append(". ").append(r.get("time")).append(" ")
                        .append(r.get("summary")).append("\n");
            }
        }
        return truncate(sb.toString().trim(), 1000);
    }

    private List<Map<String, Object>> therapistOptions(Long patientId) {
        List<Therapist> all = therapistMapper.selectList(new LambdaQueryWrapper<Therapist>()
                .eq(Therapist::getAuditStatus, "approved")
                .orderByAsc(Therapist::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Therapist t : all) {
            User u = userMapper.selectById(t.getUserId());
            if (u == null || u.getEnabled() == null || u.getEnabled() != 1) {
                continue;
            }
            Long active = helpRequestMapper.selectCount(new LambdaQueryWrapper<HelpRequest>()
                    .eq(HelpRequest::getPatientId, patientId)
                    .eq(HelpRequest::getTherapistId, t.getId())
                    .in(HelpRequest::getStatus, "pending", "serving"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("name", u.getRealName());
            m.put("title", t.getTitle());
            m.put("specialty", t.getSpecialty());
            m.put("hasActiveRequest", active != null && active > 0);
            result.add(m);
        }
        return result;
    }

    private static class RecordBrief {
        private String recordType;
        private LocalDateTime sortTime;
        private String timeText;
        private String summary;
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        String v = text.trim();
        if (v.length() <= max) {
            return v;
        }
        return v.substring(0, max - 1) + "…";
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }
}
