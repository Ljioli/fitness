package com.fitness.modules.patient.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fitness.common.BizConstants;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.DiscomfortRecord;
import com.fitness.entity.ExerciseRecord;
import com.fitness.entity.Patient;
import com.fitness.entity.RiskAlert;
import com.fitness.mapper.DiscomfortRecordMapper;
import com.fitness.mapper.ExerciseRecordMapper;
import com.fitness.modules.patient.dto.CheckinRequest;
import com.fitness.modules.patient.dto.DiscomfortRequest;
import com.fitness.modules.patient.dto.ExerciseRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 模块3：康复记录（一次打卡、单独不适、筛选分页、编辑、软删除）。
 * 运动与不适可关联保存；所有查询自动排除软删除记录。
 */
@Service
@RequiredArgsConstructor
public class RehabRecordService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Set<String> RECORD_TYPES = Set.of("all", "exercise", "discomfort");

    private final PatientService patientService;
    private final ExerciseRecordMapper exerciseRecordMapper;
    private final DiscomfortRecordMapper discomfortRecordMapper;
    private final RehabRecordSupport support;
    private final RiskService riskService;

    // ================= 选项 =================

    public Map<String, Object> options() {
        return support.options();
    }

    // ================= 列表：日期范围 / 类型 / 部位 / 分页 =================

    public Map<String, Object> records(Long userId, String startDate, String endDate, String type,
                                       String bodyPart, Integer page, Integer size) {
        Patient patient = patientService.requirePatient(userId);
        LocalDate start = parseOptionalDate(startDate, "开始日期格式应为yyyy-MM-dd");
        LocalDate end = parseOptionalDate(endDate, "结束日期格式应为yyyy-MM-dd");
        if (start != null && end != null && start.isAfter(end)) {
            throw paramError("开始日期不能晚于结束日期");
        }
        String recordType = type == null || type.isBlank() ? "all" : type.trim().toLowerCase();
        if (!RECORD_TYPES.contains(recordType)) {
            throw paramError("记录类型筛选不合法");
        }
        String bodyPartCode = null;
        if (bodyPart != null && !bodyPart.isBlank()) {
            bodyPartCode = support.resolveCode(RehabRecordSupport.DICT_BODY_PART, bodyPart,
                    "请选择身体部位", "身体部位筛选不在可选范围内");
        }
        int pageNo = page == null ? 1 : page;
        if (pageNo < 1) {
            throw paramError("页码必须大于0");
        }
        int pageSize = size == null ? 10 : size;
        if (pageSize < 1 || pageSize > 100) {
            throw paramError("每页条数需在1-100之间");
        }

        List<ExerciseRecord> allExercises = exerciseRecordMapper.selectList(new LambdaQueryWrapper<ExerciseRecord>()
                .eq(ExerciseRecord::getPatientId, patient.getId())
                .orderByDesc(ExerciseRecord::getExerciseDate)
                .orderByDesc(ExerciseRecord::getId));
        List<DiscomfortRecord> allDiscomforts = discomfortRecordMapper.selectList(new LambdaQueryWrapper<DiscomfortRecord>()
                .eq(DiscomfortRecord::getPatientId, patient.getId())
                .orderByDesc(DiscomfortRecord::getOccurTime)
                .orderByDesc(DiscomfortRecord::getId));

        Map<Long, ExerciseRecord> exerciseById = new LinkedHashMap<>();
        for (ExerciseRecord e : allExercises) {
            exerciseById.put(e.getId(), e);
        }
        Map<Long, List<DiscomfortRecord>> discomfortsByExercise = new LinkedHashMap<>();
        for (DiscomfortRecord d : allDiscomforts) {
            if (d.getExerciseRecordId() != null) {
                discomfortsByExercise.computeIfAbsent(d.getExerciseRecordId(), k -> new ArrayList<>()).add(d);
            }
        }

        List<TimelineEntry> entries = new ArrayList<>();
        boolean includeExercise = "all".equals(recordType) || "exercise".equals(recordType);
        boolean includeDiscomfort = "all".equals(recordType) || "discomfort".equals(recordType);

        if (includeExercise) {
            for (ExerciseRecord e : allExercises) {
                if (start != null && e.getExerciseDate() != null && e.getExerciseDate().isBefore(start)) {
                    continue;
                }
                if (end != null && e.getExerciseDate() != null && e.getExerciseDate().isAfter(end)) {
                    continue;
                }
                List<DiscomfortRecord> linked = discomfortsByExercise.getOrDefault(e.getId(), Collections.emptyList());
                if (bodyPartCode != null) {
                    boolean matched = false;
                    for (DiscomfortRecord d : linked) {
                        String linkedPartCode = trimToNull(d.getBodyPartCode());
                        if (linkedPartCode == null) {
                            linkedPartCode = support.inferBodyPartCode(d.getBodyPart());
                        }
                        if (bodyPartCode.equals(linkedPartCode)) {
                            matched = true;
                            break;
                        }
                    }
                    if (!matched) {
                        continue;
                    }
                }
                entries.add(new TimelineEntry("exercise", e, null, exerciseSortTime(e), e.getId()));
            }
        }
        if (includeDiscomfort) {
            for (DiscomfortRecord d : allDiscomforts) {
                LocalDate date = discomfortDate(d);
                if (start != null && (date == null || date.isBefore(start))) {
                    continue;
                }
                if (end != null && (date == null || date.isAfter(end))) {
                    continue;
                }
                String recordPartCode = trimToNull(d.getBodyPartCode());
                if (recordPartCode == null) {
                    recordPartCode = support.inferBodyPartCode(d.getBodyPart());
                }
                if (bodyPartCode != null && !bodyPartCode.equals(recordPartCode)) {
                    continue;
                }
                entries.add(new TimelineEntry("discomfort", null, d, discomfortSortTime(d), d.getId()));
            }
        }

        entries.sort((a, b) -> {
            LocalDateTime ta = a.sortTime;
            LocalDateTime tb = b.sortTime;
            int cmp;
            if (ta == null && tb == null) {
                cmp = 0;
            } else if (ta == null) {
                cmp = 1;
            } else if (tb == null) {
                cmp = -1;
            } else {
                cmp = tb.compareTo(ta);
            }
            if (cmp != 0) {
                return cmp;
            }
            cmp = Long.compare(b.id == null ? 0L : b.id, a.id == null ? 0L : a.id);
            if (cmp != 0) {
                return cmp;
            }
            return a.recordType.compareTo(b.recordType);
        });

        long total = entries.size();
        int pages = total == 0 ? 0 : (int) ((total + pageSize - 1) / pageSize);
        List<Map<String, Object>> records = new ArrayList<>();
        Map<String, RiskAlert> riskIndex = riskService.alertIndex(patient.getId());
        long startIdx = (long) (pageNo - 1) * pageSize;
        if (startIdx < total) {
            int toIdx = (int) Math.min(total, startIdx + pageSize);
            for (int i = (int) startIdx; i < toIdx; i++) {
                TimelineEntry entry = entries.get(i);
                if ("exercise".equals(entry.recordType)) {
                    List<DiscomfortRecord> linked = discomfortsByExercise.getOrDefault(
                            entry.exercise.getId(), Collections.emptyList());
                    Map<String, Object> item = exerciseMap(entry.exercise, linked);
                    attachRisk(item, RiskService.SOURCE_EXERCISE, entry.exercise.getId(), riskIndex);
                    records.add(item);
                } else {
                    ExerciseRecord linked = entry.discomfort.getExerciseRecordId() == null
                            ? null : exerciseById.get(entry.discomfort.getExerciseRecordId());
                    Map<String, Object> item = discomfortMap(entry.discomfort, linked, true);
                    attachRisk(item, RiskService.SOURCE_DISCOMFORT, entry.discomfort.getId(), riskIndex);
                    records.add(item);
                }
            }
        }

        List<Map<String, Object>> exerciseList = new ArrayList<>();
        List<Map<String, Object>> discomfortList = new ArrayList<>();
        for (Map<String, Object> item : records) {
            if ("exercise".equals(item.get("recordType"))) {
                exerciseList.add(item);
            } else {
                discomfortList.add(item);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", records);
        result.put("total", total);
        result.put("page", pageNo);
        result.put("size", pageSize);
        result.put("pages", pages);
        // 兼容旧字段：当前页中的运动/不适子集
        result.put("exercise", exerciseList);
        result.put("discomfort", discomfortList);
        return result;
    }

    // ================= 今日打卡（运动 + 可选不适，事务） =================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCheckin(Long userId, CheckinRequest req) {
        Patient patient = patientService.requirePatient(userId);
        if (req.getExerciseDone() == null) {
            throw paramError("请选择今天是否完成运动");
        }
        if (req.getHasDiscomfort() == null) {
            throw paramError("请选择是否出现不适");
        }
        boolean exerciseDone = Boolean.TRUE.equals(req.getExerciseDone());
        boolean hasDiscomfort = Boolean.TRUE.equals(req.getHasDiscomfort());
        if (!exerciseDone && !hasDiscomfort) {
            throw paramError("请至少记录一次运动或一次不适");
        }
        if (exerciseDone && req.getExercise() == null) {
            throw paramError("请填写运动记录内容");
        }
        if (hasDiscomfort && req.getDiscomfort() == null) {
            throw paramError("请填写不适记录内容");
        }

        ExerciseRecord savedExercise = null;
        DiscomfortRecord savedDiscomfort = null;
        if (exerciseDone) {
            savedExercise = new ExerciseRecord();
            fillExercise(savedExercise, patient.getId(), req.getExercise(), true);
            exerciseRecordMapper.insert(savedExercise);
        }
        if (hasDiscomfort) {
            savedDiscomfort = new DiscomfortRecord();
            fillDiscomfort(savedDiscomfort, patient.getId(), req.getDiscomfort(),
                    savedExercise == null ? null : savedExercise.getId(), true);
            discomfortRecordMapper.insert(savedDiscomfort);
        }

        ExerciseRecord freshExercise = savedExercise == null ? null
                : exerciseRecordMapper.selectById(savedExercise.getId());
        DiscomfortRecord freshDiscomfort = savedDiscomfort == null ? null
                : discomfortRecordMapper.selectById(savedDiscomfort.getId());

        RiskAlert alert = freshDiscomfort != null
                ? riskService.evaluateDiscomfort(freshDiscomfort)
                : riskService.evaluateExercise(freshExercise);

        Map<String, Object> result = new LinkedHashMap<>();
        if (freshExercise != null) {
            List<DiscomfortRecord> linked = discomfortRecordMapper.selectList(new LambdaQueryWrapper<DiscomfortRecord>()
                    .eq(DiscomfortRecord::getPatientId, patient.getId())
                    .eq(DiscomfortRecord::getExerciseRecordId, freshExercise.getId())
                    .orderByAsc(DiscomfortRecord::getOccurTime)
                    .orderByAsc(DiscomfortRecord::getId));
            result.put("exercise", exerciseMap(freshExercise, linked));
        } else {
            result.put("exercise", null);
        }
        result.put("discomfort", freshDiscomfort == null ? null : discomfortMap(freshDiscomfort, freshExercise, true));
        putRiskResult(result, alert);
        return result;
    }

    // ================= 单独新增（兼容旧接口） =================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addExercise(Long userId, ExerciseRequest req) {
        Patient patient = patientService.requirePatient(userId);
        ExerciseRecord record = new ExerciseRecord();
        fillExercise(record, patient.getId(), req, true);
        exerciseRecordMapper.insert(record);
        ExerciseRecord fresh = exerciseRecordMapper.selectById(record.getId());
        Map<String, Object> result = exerciseMap(fresh, Collections.emptyList());
        putRiskResult(result, riskService.evaluateExercise(fresh));
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addDiscomfort(Long userId, DiscomfortRequest req) {
        Patient patient = patientService.requirePatient(userId);
        DiscomfortRecord record = new DiscomfortRecord();
        fillDiscomfort(record, patient.getId(), req, null, true);
        discomfortRecordMapper.insert(record);
        DiscomfortRecord fresh = discomfortRecordMapper.selectById(record.getId());
        Map<String, Object> result = discomfortMap(fresh, null, true);
        putRiskResult(result, riskService.evaluateDiscomfort(fresh));
        return result;
    }

    // ================= 编辑 =================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateExercise(Long userId, Long id, ExerciseRequest req) {
        Patient patient = patientService.requirePatient(userId);
        ExerciseRecord existing = findOwnedExercise(patient.getId(), id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "运动记录不存在或已删除");
        }
        fillExercise(existing, patient.getId(), req, false);
        persistExerciseUpdate(existing);
        ExerciseRecord fresh = exerciseRecordMapper.selectById(id);
        List<DiscomfortRecord> linked = discomfortRecordMapper.selectList(new LambdaQueryWrapper<DiscomfortRecord>()
                .eq(DiscomfortRecord::getPatientId, patient.getId())
                .eq(DiscomfortRecord::getExerciseRecordId, id)
                .orderByAsc(DiscomfortRecord::getOccurTime)
                .orderByAsc(DiscomfortRecord::getId));
        Map<String, Object> result = exerciseMap(fresh, linked);
        putRiskResult(result, riskService.evaluateExerciseRecord(fresh));
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateDiscomfort(Long userId, Long id, DiscomfortRequest req) {
        Patient patient = patientService.requirePatient(userId);
        DiscomfortRecord existing = findOwnedDiscomfort(patient.getId(), id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "不适记录不存在或已删除");
        }
        fillDiscomfort(existing, patient.getId(), req, existing.getExerciseRecordId(), false);
        persistDiscomfortUpdate(existing);
        DiscomfortRecord fresh = discomfortRecordMapper.selectById(id);
        ExerciseRecord linked = fresh.getExerciseRecordId() == null ? null
                : exerciseRecordMapper.selectById(fresh.getExerciseRecordId());
        Map<String, Object> result = discomfortMap(fresh, linked, true);
        putRiskResult(result, riskService.evaluateDiscomfort(fresh));
        return result;
    }

    // ================= 软删除 =================

    @Transactional(rollbackFor = Exception.class)
    public void deleteExercise(Long userId, Long id) {
        Patient patient = patientService.requirePatient(userId);
        ExerciseRecord existing = findOwnedExercise(patient.getId(), id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "运动记录不存在或已删除");
        }
        // 先关闭运动及其关联不适的预警（关联不适随后会被一并软删除），再执行软删除
        riskService.closeByExerciseDeletion(patient.getId(), id);
        LocalDateTime now = LocalDateTime.now();
        exerciseRecordMapper.update(null, new LambdaUpdateWrapper<ExerciseRecord>()
                .eq(ExerciseRecord::getId, id)
                .eq(ExerciseRecord::getPatientId, patient.getId())
                .set(ExerciseRecord::getDeleted, 1)
                .set(ExerciseRecord::getUpdatedAt, now));
        // 关联不适随运动记录一并软删除，避免留下无归属的关联记录
        discomfortRecordMapper.update(null, new LambdaUpdateWrapper<DiscomfortRecord>()
                .eq(DiscomfortRecord::getPatientId, patient.getId())
                .eq(DiscomfortRecord::getExerciseRecordId, id)
                .set(DiscomfortRecord::getDeleted, 1)
                .set(DiscomfortRecord::getUpdatedAt, now));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteDiscomfort(Long userId, Long id) {
        Patient patient = patientService.requirePatient(userId);
        DiscomfortRecord existing = findOwnedDiscomfort(patient.getId(), id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "不适记录不存在或已删除");
        }
        discomfortRecordMapper.update(null, new LambdaUpdateWrapper<DiscomfortRecord>()
                .eq(DiscomfortRecord::getId, id)
                .eq(DiscomfortRecord::getPatientId, patient.getId())
                .set(DiscomfortRecord::getDeleted, 1)
                .set(DiscomfortRecord::getUpdatedAt, LocalDateTime.now()));
        // 关闭该不适记录的预警；如其关联的运动记录仍存在，则重新评估运动本身
        riskService.closeByDiscomfortDeletion(existing);
    }

    // ================= 表单校验与字段填充 =================

    private void fillExercise(ExerciseRecord record, Long patientId, ExerciseRequest req, boolean isNew) {
        if (req == null) {
            throw paramError("请填写运动记录内容");
        }
        String codeRaw = trimToNull(req.getExerciseCode());
        String legacyType = trimToNull(req.getExerciseType());
        String otherText = trimToNull(req.getExerciseOther());
        String code;
        if (codeRaw != null) {
            code = support.resolveCode(RehabRecordSupport.DICT_EXERCISE, codeRaw,
                    "请选择运动项目", "运动项目不在可选范围内，请重新选择");
        } else if (legacyType != null) {
            String byName = support.findCodeByName(RehabRecordSupport.DICT_EXERCISE, legacyType);
            if (byName != null) {
                code = byName;
            } else {
                code = "other";
                if (otherText == null) {
                    otherText = legacyType;
                }
            }
        } else {
            throw paramError("请选择运动项目");
        }
        String exerciseType;
        if ("other".equals(code)) {
            if (otherText == null) {
                otherText = legacyType;
            }
            if (otherText == null) {
                throw paramError("选择“其他运动”时请填写具体运动名称");
            }
            if (otherText.length() > 50) {
                throw paramError("其他运动名称不能超过50字");
            }
            exerciseType = otherText;
        } else {
            exerciseType = support.textOf(RehabRecordSupport.DICT_EXERCISE, code);
            if (exerciseType == null || exerciseType.isBlank()) {
                exerciseType = code;
            }
        }

        LocalDate date = parseExerciseDate(req.getExerciseDate());
        if (date.isAfter(LocalDate.now())) {
            throw paramError("运动日期不能晚于今天");
        }
        if (req.getDuration() == null) {
            throw paramError("请填写运动时长");
        }
        if (req.getDuration() < 1 || req.getDuration() > 600) {
            throw paramError("运动时长需在1-600分钟之间");
        }
        if (req.getSets() != null && (req.getSets() < 1 || req.getSets() > 999)) {
            throw paramError("组数需在1-999之间");
        }
        if (req.getReps() != null && (req.getReps() < 1 || req.getReps() > 9999)) {
            throw paramError("每组次数需在1-9999之间");
        }
        String intensityRaw = trimToNull(req.getIntensity());
        if (intensityRaw == null) {
            throw paramError("请选择运动强度");
        }
        String intensity = support.resolveIntensity(intensityRaw);
        if (req.getRpe() != null && (req.getRpe() < 1 || req.getRpe() > 10)) {
            throw paramError("主观疲劳度需在1-10之间");
        }
        if (req.getPainBefore() != null && (req.getPainBefore() < 0 || req.getPainBefore() > 10)) {
            throw paramError("训练前疼痛评分需在0-10之间");
        }
        if (req.getPainAfter() != null && (req.getPainAfter() < 0 || req.getPainAfter() > 10)) {
            throw paramError("训练后疼痛评分需在0-10之间");
        }
        String completionRaw = trimToNull(req.getCompletionStatus());
        if (completionRaw == null) {
            throw paramError("请选择运动完成情况");
        }
        String completionStatus = support.resolveCode(RehabRecordSupport.DICT_COMPLETION, completionRaw,
                "请选择运动完成情况", "完成情况不在可选范围内，请重新选择");
        String stopReason = trimToNull(req.getStopReason());
        if (!"completed".equals(completionStatus)) {
            if (stopReason == null) {
                throw paramError("未完成或中途停止时请填写停止原因");
            }
            if (stopReason.length() > 500) {
                throw paramError("停止原因不能超过500字");
            }
        } else {
            stopReason = null;
        }
        String remark = trimToNull(req.getRemark());
        if (remark != null && remark.length() > 500) {
            throw paramError("备注不能超过500字");
        }

        LocalDateTime now = LocalDateTime.now();
        record.setPatientId(patientId);
        record.setExerciseCode(code);
        record.setExerciseType(exerciseType);
        record.setExerciseDate(date);
        record.setDuration(req.getDuration());
        record.setSets(req.getSets());
        record.setReps(req.getReps());
        record.setIntensity(intensity);
        record.setRpe(req.getRpe());
        record.setPainBefore(req.getPainBefore());
        record.setPainAfter(req.getPainAfter());
        record.setCompletionStatus(completionStatus);
        record.setStopReason(stopReason);
        record.setRemark(remark);
        if (isNew) {
            record.setCreatedAt(now);
            record.setDeleted(0);
        }
        record.setUpdatedAt(now);
    }

    private void fillDiscomfort(DiscomfortRecord record, Long patientId, DiscomfortRequest req,
                                Long exerciseRecordId, boolean isNew) {
        if (req == null) {
            throw paramError("请填写不适记录内容");
        }
        String codeRaw = trimToNull(req.getBodyPartCode());
        String legacyPart = trimToNull(req.getBodyPart());
        String otherText = trimToNull(req.getBodyPartOther());
        String bodyPartCode;
        String bodyPart;
        if (codeRaw != null) {
            bodyPartCode = support.resolveCode(RehabRecordSupport.DICT_BODY_PART, codeRaw,
                    "请选择不适部位", "不适部位不在可选范围内，请重新选择");
            if ("other".equals(bodyPartCode)) {
                if (otherText == null) {
                    otherText = legacyPart;
                }
                if (otherText == null) {
                    throw paramError("选择“其他部位”时请填写具体不适部位");
                }
                if (otherText.length() > 50) {
                    throw paramError("其他部位名称不能超过50字");
                }
                bodyPart = otherText;
            } else {
                bodyPart = support.textOf(RehabRecordSupport.DICT_BODY_PART, bodyPartCode);
                if (bodyPart == null || bodyPart.isBlank()) {
                    bodyPart = bodyPartCode;
                }
            }
        } else if (legacyPart != null) {
            bodyPartCode = support.inferBodyPartCode(legacyPart);
            if (bodyPartCode == null) {
                bodyPartCode = "other";
            }
            if ("other".equals(bodyPartCode) && legacyPart.length() > 50) {
                throw paramError("不适部位不能超过50字");
            }
            bodyPart = legacyPart;
        } else {
            throw paramError("请选择不适部位");
        }

        String symptomRaw = trimToNull(req.getSymptomType());
        if (symptomRaw == null) {
            throw paramError("请选择症状类型");
        }
        String symptomType = support.resolveCode(RehabRecordSupport.DICT_SYMPTOM, symptomRaw,
                "请选择症状类型", "症状类型不在可选范围内，请重新选择");
        String description = trimToNull(req.getDescription());
        if (description != null && description.length() > 1000) {
            throw paramError("症状描述不能超过1000字");
        }
        if ("other".equals(symptomType) && description == null) {
            throw paramError("选择“其他症状”时请填写症状描述");
        }

        String severityRaw = trimToNull(req.getSeverity());
        if (severityRaw == null) {
            throw paramError("请选择不适程度");
        }
        String severity = support.resolveCode(RehabRecordSupport.DICT_SEVERITY, severityRaw,
                "请选择不适程度", "不适程度不在可选范围内，请重新选择");
        if (req.getPainScore() == null) {
            throw paramError("请选择疼痛评分（0-10）");
        }
        if (req.getPainScore() < 0 || req.getPainScore() > 10) {
            throw paramError("疼痛评分需在0-10之间");
        }
        if (req.getDurationMinutes() != null
                && (req.getDurationMinutes() < 0 || req.getDurationMinutes() > 1440)) {
            throw paramError("持续时间需在0-1440分钟之间");
        }
        String triggerRaw = trimToNull(req.getTriggerScene());
        if (triggerRaw == null) {
            throw paramError("请选择触发场景");
        }
        String triggerScene = support.resolveCode(RehabRecordSupport.DICT_TRIGGER, triggerRaw,
                "请选择触发场景", "触发场景不在可选范围内，请重新选择");
        LocalDateTime occurTime = parseOccurTime(req.getOccurTime());
        if (occurTime.isAfter(LocalDateTime.now().plusMinutes(1))) {
            throw paramError("发生时间不能晚于当前时间");
        }
        String remark = trimToNull(req.getRemark());
        if (remark != null && remark.length() > 500) {
            throw paramError("备注不能超过500字");
        }

        LocalDateTime now = LocalDateTime.now();
        record.setPatientId(patientId);
        record.setExerciseRecordId(exerciseRecordId);
        record.setBodyPartCode(bodyPartCode);
        record.setBodyPart(bodyPart);
        record.setSymptomType(symptomType);
        record.setPainScore(req.getPainScore());
        record.setDurationMinutes(req.getDurationMinutes());
        record.setTriggerScene(triggerScene);
        record.setDescription(description);
        record.setOccurTime(occurTime);
        record.setSeverity(severity);
        record.setRemark(remark);
        if (isNew) {
            record.setSource("manual");
            record.setCreatedAt(now);
            record.setDeleted(0);
        }
        record.setUpdatedAt(now);
    }

    // ================= 更新与查询辅助 =================

    private void persistExerciseUpdate(ExerciseRecord r) {
        exerciseRecordMapper.update(null, new LambdaUpdateWrapper<ExerciseRecord>()
                .eq(ExerciseRecord::getId, r.getId())
                .eq(ExerciseRecord::getPatientId, r.getPatientId())
                .set(ExerciseRecord::getExerciseCode, r.getExerciseCode())
                .set(ExerciseRecord::getExerciseType, r.getExerciseType())
                .set(ExerciseRecord::getExerciseDate, r.getExerciseDate())
                .set(ExerciseRecord::getDuration, r.getDuration())
                .set(ExerciseRecord::getSets, r.getSets())
                .set(ExerciseRecord::getReps, r.getReps())
                .set(ExerciseRecord::getIntensity, r.getIntensity())
                .set(ExerciseRecord::getRpe, r.getRpe())
                .set(ExerciseRecord::getPainBefore, r.getPainBefore())
                .set(ExerciseRecord::getPainAfter, r.getPainAfter())
                .set(ExerciseRecord::getCompletionStatus, r.getCompletionStatus())
                .set(ExerciseRecord::getStopReason, r.getStopReason())
                .set(ExerciseRecord::getRemark, r.getRemark())
                .set(ExerciseRecord::getUpdatedAt, r.getUpdatedAt()));
    }

    private void persistDiscomfortUpdate(DiscomfortRecord r) {
        discomfortRecordMapper.update(null, new LambdaUpdateWrapper<DiscomfortRecord>()
                .eq(DiscomfortRecord::getId, r.getId())
                .eq(DiscomfortRecord::getPatientId, r.getPatientId())
                .set(DiscomfortRecord::getExerciseRecordId, r.getExerciseRecordId())
                .set(DiscomfortRecord::getBodyPartCode, r.getBodyPartCode())
                .set(DiscomfortRecord::getBodyPart, r.getBodyPart())
                .set(DiscomfortRecord::getSymptomType, r.getSymptomType())
                .set(DiscomfortRecord::getPainScore, r.getPainScore())
                .set(DiscomfortRecord::getDurationMinutes, r.getDurationMinutes())
                .set(DiscomfortRecord::getTriggerScene, r.getTriggerScene())
                .set(DiscomfortRecord::getDescription, r.getDescription())
                .set(DiscomfortRecord::getOccurTime, r.getOccurTime())
                .set(DiscomfortRecord::getSeverity, r.getSeverity())
                .set(DiscomfortRecord::getRemark, r.getRemark())
                .set(DiscomfortRecord::getUpdatedAt, r.getUpdatedAt()));
    }

    private ExerciseRecord findOwnedExercise(Long patientId, Long id) {
        if (id == null) {
            return null;
        }
        return exerciseRecordMapper.selectOne(new LambdaQueryWrapper<ExerciseRecord>()
                .eq(ExerciseRecord::getId, id)
                .eq(ExerciseRecord::getPatientId, patientId));
    }

    private DiscomfortRecord findOwnedDiscomfort(Long patientId, Long id) {
        if (id == null) {
            return null;
        }
        return discomfortRecordMapper.selectOne(new LambdaQueryWrapper<DiscomfortRecord>()
                .eq(DiscomfortRecord::getId, id)
                .eq(DiscomfortRecord::getPatientId, patientId));
    }

    private Map<String, Object> exerciseMap(ExerciseRecord r, List<DiscomfortRecord> linked) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("recordType", "exercise");
        m.put("type", "exercise");
        String exerciseCode = trimToNull(r.getExerciseCode());
        if (exerciseCode == null) {
            exerciseCode = support.findCodeByName(RehabRecordSupport.DICT_EXERCISE, r.getExerciseType());
            if (exerciseCode == null) {
                exerciseCode = "other";
            }
        }
        m.put("exerciseCode", exerciseCode);
        m.put("exerciseType", support.exerciseDisplay(r));
        m.put("exerciseOther", "other".equals(exerciseCode) ? r.getExerciseType() : null);
        m.put("exerciseDate", r.getExerciseDate());
        m.put("duration", r.getDuration());
        m.put("sets", r.getSets());
        m.put("reps", r.getReps());
        m.put("intensity", r.getIntensity());
        m.put("intensityText", support.textOf(RehabRecordSupport.DICT_INTENSITY, r.getIntensity()));
        m.put("rpe", r.getRpe());
        m.put("painBefore", r.getPainBefore());
        m.put("painAfter", r.getPainAfter());
        m.put("completionStatus", r.getCompletionStatus());
        m.put("completionStatusText", support.textOf(RehabRecordSupport.DICT_COMPLETION, r.getCompletionStatus()));
        m.put("stopReason", r.getStopReason());
        m.put("remark", r.getRemark());
        m.put("createdAt", r.getCreatedAt());
        m.put("updatedAt", r.getUpdatedAt());
        List<Map<String, Object>> discomforts = new ArrayList<>();
        if (linked != null) {
            for (DiscomfortRecord d : linked) {
                discomforts.add(discomfortMap(d, null, false));
            }
        }
        m.put("discomforts", discomforts);
        return m;
    }

    private Map<String, Object> discomfortMap(DiscomfortRecord d, ExerciseRecord linkedExercise, boolean includeLinked) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("recordType", "discomfort");
        m.put("type", "discomfort");
        m.put("exerciseRecordId", d.getExerciseRecordId());
        m.put("linkedExercise", includeLinked && linkedExercise != null ? linkedExerciseBrief(linkedExercise) : null);
        String bodyPartCode = trimToNull(d.getBodyPartCode());
        if (bodyPartCode == null) {
            bodyPartCode = support.inferBodyPartCode(d.getBodyPart());
        }
        m.put("bodyPartCode", bodyPartCode);
        m.put("bodyPart", d.getBodyPart());
        m.put("bodyPartOther", "other".equals(bodyPartCode) ? d.getBodyPart() : null);
        m.put("bodyPartText", support.bodyPartDisplay(d));
        m.put("symptomType", d.getSymptomType());
        m.put("symptomTypeText", support.textOf(RehabRecordSupport.DICT_SYMPTOM, d.getSymptomType()));
        m.put("severity", d.getSeverity());
        m.put("severityText", support.textOf(RehabRecordSupport.DICT_SEVERITY, d.getSeverity()));
        m.put("painScore", d.getPainScore());
        m.put("durationMinutes", d.getDurationMinutes());
        m.put("triggerScene", d.getTriggerScene());
        m.put("triggerSceneText", support.textOf(RehabRecordSupport.DICT_TRIGGER, d.getTriggerScene()));
        m.put("description", d.getDescription());
        m.put("occurTime", d.getOccurTime());
        m.put("source", d.getSource());
        m.put("remark", d.getRemark());
        m.put("createdAt", d.getCreatedAt());
        m.put("updatedAt", d.getUpdatedAt());
        return m;
    }

    private Map<String, Object> linkedExerciseBrief(ExerciseRecord e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("exerciseCode", e.getExerciseCode());
        m.put("exerciseType", support.exerciseDisplay(e));
        m.put("exerciseDate", e.getExerciseDate());
        return m;
    }

    private void attachRisk(Map<String, Object> record, String sourceType, Long sourceId,
                            Map<String, RiskAlert> index) {
        if (record == null || index == null || sourceId == null) {
            return;
        }
        RiskAlert alert = index.get(sourceType + ":" + sourceId);
        if (alert == null || RiskService.STATUS_CLOSED.equals(alert.getStatus())) {
            return;
        }
        record.put("riskLevel", alert.getRiskLevel());
        record.put("riskLevelText", BizConstants.riskLevelText(alert.getRiskLevel()));
        record.put("riskMessage", alert.getMessage());
        record.put("suggestion", alert.getSuggestion());
        record.put("ruleCode", alert.getRuleCode());
        record.put("alertId", alert.getId());
        record.put("alertStatus", alert.getStatus());
        record.put("alertStatusText", BizConstants.riskStatusText(alert.getStatus()));
    }

    /** 记录提交/编辑接口统一返回：riskLevel、riskMessage、suggestion、alertId 及状态辅助字段 */
    private void putRiskResult(Map<String, Object> result, RiskAlert alert) {
        if (result == null || alert == null) {
            return;
        }
        result.put("riskLevel", alert.getRiskLevel());
        result.put("riskLevelText", BizConstants.riskLevelText(alert.getRiskLevel()));
        result.put("riskMessage", alert.getMessage());
        result.put("suggestion", alert.getSuggestion());
        result.put("alertId", alert.getId());
        result.put("ruleCode", alert.getRuleCode());
        result.put("alertStatus", alert.getStatus());
        result.put("alertStatusText", BizConstants.riskStatusText(alert.getStatus()));
        result.put("riskSourceType", alert.getSourceType());
        result.put("riskSourceId", alert.getSourceId());
    }

    private LocalDate discomfortDate(DiscomfortRecord d) {
        LocalDateTime t = d.getOccurTime() != null ? d.getOccurTime() : d.getCreatedAt();
        return t == null ? null : t.toLocalDate();
    }

    private LocalDateTime discomfortSortTime(DiscomfortRecord d) {
        if (d.getOccurTime() != null) {
            return d.getOccurTime();
        }
        return d.getCreatedAt();
    }

    private LocalDateTime exerciseSortTime(ExerciseRecord e) {
        if (e.getExerciseDate() == null) {
            return e.getCreatedAt();
        }
        LocalTime time = e.getCreatedAt() == null ? LocalTime.MIN : e.getCreatedAt().toLocalTime();
        return e.getExerciseDate().atTime(time);
    }

    private LocalDate parseOptionalDate(String value, String message) {
        String v = trimToNull(value);
        if (v == null) {
            return null;
        }
        try {
            return LocalDate.parse(v, DATE_FMT);
        } catch (DateTimeParseException e) {
            throw paramError(message);
        }
    }

    private LocalDate parseExerciseDate(String value) {
        String v = trimToNull(value);
        if (v == null) {
            throw paramError("请选择运动日期");
        }
        try {
            return LocalDate.parse(v, DATE_FMT);
        } catch (DateTimeParseException e) {
            throw paramError("运动日期格式应为yyyy-MM-dd");
        }
    }

    private LocalDateTime parseOccurTime(String value) {
        String v = trimToNull(value);
        if (v == null) {
            throw paramError("请选择不适发生时间");
        }
        try {
            if (v.contains("T")) {
                return LocalDateTime.parse(v);
            }
            return LocalDateTime.parse(v, DATETIME_FMT);
        } catch (DateTimeParseException e) {
            throw paramError("发生时间格式应为yyyy-MM-dd HH:mm:ss");
        }
    }

    private static BusinessException paramError(String message) {
        return new BusinessException(ResultCode.PARAM_ERROR.getCode(), message);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }

    private static class TimelineEntry {
        private final String recordType;
        private final ExerciseRecord exercise;
        private final DiscomfortRecord discomfort;
        private final LocalDateTime sortTime;
        private final Long id;

        private TimelineEntry(String recordType, ExerciseRecord exercise, DiscomfortRecord discomfort,
                              LocalDateTime sortTime, Long id) {
            this.recordType = recordType;
            this.exercise = exercise;
            this.discomfort = discomfort;
            this.sortTime = sortTime;
            this.id = id;
        }
    }
}
