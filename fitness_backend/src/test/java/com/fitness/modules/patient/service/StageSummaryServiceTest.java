package com.fitness.modules.patient.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.common.BusinessException;
import com.fitness.entity.DiscomfortRecord;
import com.fitness.entity.ExerciseRecord;
import com.fitness.entity.Guidance;
import com.fitness.entity.HelpRequest;
import com.fitness.entity.Patient;
import com.fitness.entity.RiskAlert;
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
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模块5 阶段总结单元测试（Mockito，不依赖数据库）：
 * 周期参数、数据不足提示、去重更新、指标统计、最近不适排序、风险事件口径、
 * 康复师建议过滤、上一周期对比与六段式正文。
 */
class StageSummaryServiceTest {

    private UserMapper userMapper;
    private PatientMapper patientMapper;
    private TherapistMapper therapistMapper;
    private HelpRequestMapper helpRequestMapper;
    private AuthorizationMapper authorizationMapper;
    private ExerciseRecordMapper exerciseRecordMapper;
    private DiscomfortRecordMapper discomfortRecordMapper;
    private GuidanceMapper guidanceMapper;
    private StageSummaryMapper stageSummaryMapper;
    private KnowledgeDocMapper knowledgeDocMapper;
    private DictMapper dictMapper;
    private RehabProfileSupport rehabProfileSupport;
    private RehabRecordSupport rehabRecordSupport;
    private RiskService riskService;
    private PatientService service;

    private final Long userId = 4L;
    private final Long patientId = 1L;

    @BeforeAll
    static void initLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, StageSummary.class);
        TableInfoHelper.initTableInfo(assistant, Patient.class);
        TableInfoHelper.initTableInfo(assistant, ExerciseRecord.class);
        TableInfoHelper.initTableInfo(assistant, DiscomfortRecord.class);
        TableInfoHelper.initTableInfo(assistant, HelpRequest.class);
        TableInfoHelper.initTableInfo(assistant, Guidance.class);
        TableInfoHelper.initTableInfo(assistant, RiskAlert.class);
        TableInfoHelper.initTableInfo(assistant, Therapist.class);
        TableInfoHelper.initTableInfo(assistant, User.class);
    }

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        patientMapper = mock(PatientMapper.class);
        therapistMapper = mock(TherapistMapper.class);
        helpRequestMapper = mock(HelpRequestMapper.class);
        authorizationMapper = mock(AuthorizationMapper.class);
        exerciseRecordMapper = mock(ExerciseRecordMapper.class);
        discomfortRecordMapper = mock(DiscomfortRecordMapper.class);
        guidanceMapper = mock(GuidanceMapper.class);
        stageSummaryMapper = mock(StageSummaryMapper.class);
        knowledgeDocMapper = mock(KnowledgeDocMapper.class);
        dictMapper = mock(DictMapper.class);
        rehabProfileSupport = mock(RehabProfileSupport.class);
        rehabRecordSupport = mock(RehabRecordSupport.class);
        riskService = mock(RiskService.class);

        service = new PatientService(userMapper, patientMapper, therapistMapper, helpRequestMapper,
                authorizationMapper, exerciseRecordMapper, discomfortRecordMapper, guidanceMapper,
                stageSummaryMapper, knowledgeDocMapper, dictMapper, rehabProfileSupport,
                rehabRecordSupport, riskService);

        Patient patient = new Patient();
        patient.setId(patientId);
        patient.setUserId(userId);
        lenient().when(patientMapper.selectOne(any())).thenReturn(patient);

        // 字典中文口径：测试数据直接写入中文值，mock 原样返回
        lenient().when(rehabRecordSupport.textOf(anyString(), any()))
                .thenAnswer(inv -> inv.getArgument(1));
        lenient().when(rehabRecordSupport.bodyPartDisplay(any()))
                .thenAnswer(inv -> ((DiscomfortRecord) inv.getArgument(0)).getBodyPart());

        lenient().when(exerciseRecordMapper.selectList(any())).thenReturn(new ArrayList<>());
        lenient().when(discomfortRecordMapper.selectList(any())).thenReturn(new ArrayList<>());
        lenient().when(helpRequestMapper.selectList(any())).thenReturn(new ArrayList<>());
        lenient().when(riskService.alertsByPatient(anyLong())).thenReturn(new ArrayList<>());
        lenient().when(stageSummaryMapper.selectOne(any())).thenReturn(null);
    }

    private static ExerciseRecord exercise(Long id, LocalDate date, Integer duration, String completion,
                                           Integer painBefore, Integer painAfter) {
        ExerciseRecord e = new ExerciseRecord();
        e.setId(id);
        e.setPatientId(1L);
        e.setExerciseDate(date);
        e.setDuration(duration);
        e.setCompletionStatus(completion);
        e.setPainBefore(painBefore);
        e.setPainAfter(painAfter);
        return e;
    }

    private static DiscomfortRecord discomfort(Long id, LocalDateTime occurTime, String bodyPart,
                                               String severity, Integer painScore, String description) {
        DiscomfortRecord d = new DiscomfortRecord();
        d.setId(id);
        d.setPatientId(1L);
        d.setOccurTime(occurTime);
        d.setBodyPart(bodyPart);
        d.setSeverity(severity);
        d.setPainScore(painScore);
        d.setSymptomType("疼痛");
        d.setDescription(description);
        return d;
    }

    private static RiskAlert alert(Long id, String level, String status, LocalDateTime createdAt, String message,
                                   String sourceType, Long sourceId) {
        RiskAlert a = new RiskAlert();
        a.setId(id);
        a.setPatientId(1L);
        a.setSourceType(sourceType);
        a.setSourceId(sourceId);
        a.setRiskLevel(level);
        a.setRuleCode("TEST_RULE");
        a.setStatus(status);
        a.setMessage(message);
        a.setSuggestion("测试建议");
        a.setCreatedAt(createdAt);
        a.setUpdatedAt(createdAt);
        return a;
    }

    private void stubInsertAssignId(long id) {
        when(stageSummaryMapper.insert(any(StageSummary.class))).thenAnswer(inv -> {
            StageSummary s = inv.getArgument(0);
            s.setId(id);
            return 1;
        });
    }

    @Test
    void insufficientRecordsDoNotPersistAndGiveClearTips() {
        LocalDate today = LocalDate.now();
        when(discomfortRecordMapper.selectList(any())).thenReturn(List.of(
                discomfort(1L, today.minusDays(1).atTime(10, 0), "右膝外侧", "轻度", 3, "轻微不适"),
                discomfort(2L, today.atTime(9, 0), "左肩", "中度", 5, "抬手不适")));

        Map<String, Object> result = service.generateSummary(userId, 7);

        assertEquals(Boolean.FALSE, result.get("generated"));
        assertEquals(Boolean.TRUE, result.get("insufficient"));
        assertEquals(7, result.get("periodDays"));
        assertEquals(today.minusDays(6), result.get("periodStart"));
        assertEquals(today, result.get("periodEnd"));
        assertEquals(0, result.get("exerciseCount"));
        assertEquals(2, result.get("discomfortCount"));
        assertEquals(2, result.get("recordCount"));
        assertEquals(3, result.get("requiredCount"));
        assertEquals(1, result.get("missingCount"));
        assertEquals(Boolean.FALSE, result.get("oldSummaryExpired"));
        assertEquals(Boolean.FALSE, result.get("oldSummaryMarkedNow"));
        assertTrue(result.containsKey("expiredSummaryId"));
        assertEquals(null, result.get("expiredSummaryId"));
        String message = String.valueOf(result.get("message"));
        assertTrue(message.contains("近7天"));
        assertTrue(message.contains("仅 2 条"));
        assertTrue(message.contains("至少需要 3 条"));
        assertTrue(message.contains("1 条"));
        assertFalse(message.contains("已标记为过期"));
        @SuppressWarnings("unchecked")
        List<String> tips = (List<String>) result.get("needRecords");
        assertFalse(tips.isEmpty());
        assertTrue(tips.stream().anyMatch(t -> t.contains("运动记录")));
        assertTrue(tips.stream().anyMatch(t -> t.contains("递增") || t.contains("饮食") || t.contains("已删除")));
        verify(stageSummaryMapper, never()).insert(any(StageSummary.class));
        verify(stageSummaryMapper, never()).updateById(any(StageSummary.class));
    }

    @Test
    void insufficientDataMarksExistingSamePeriodSummaryExpiredAndHidden() {
        LocalDate today = LocalDate.now();
        when(discomfortRecordMapper.selectList(any())).thenReturn(List.of(
                discomfort(1L, today.minusDays(1).atTime(10, 0), "右膝外侧", "轻度", 3, "轻微不适"),
                discomfort(2L, today.atTime(9, 0), "左肩", "轻度", 2, "抬手不适")));
        StageSummary existing = new StageSummary();
        existing.setId(210L);
        existing.setPatientId(patientId);
        existing.setPeriodStart(today.minusDays(6));
        existing.setPeriodEnd(today);
        existing.setPeriodDays(7);
        existing.setContent("包含已删除记录的旧总结");
        existing.setGeneratedType("rule");
        existing.setStatus("active");
        existing.setCreatedAt(LocalDateTime.now().minusDays(1));
        existing.setUpdatedAt(LocalDateTime.now().minusDays(1));
        when(stageSummaryMapper.selectOne(any())).thenReturn(existing);

        LocalDateTime before = LocalDateTime.now();
        Map<String, Object> result = service.generateSummary(userId, 7);

        assertEquals(Boolean.FALSE, result.get("generated"));
        assertEquals(Boolean.TRUE, result.get("insufficient"));
        assertEquals(Boolean.TRUE, result.get("oldSummaryExpired"));
        assertEquals(Boolean.TRUE, result.get("oldSummaryMarkedNow"));
        assertEquals(210L, result.get("expiredSummaryId"));
        assertTrue(String.valueOf(result.get("message")).contains("已标记为过期"));
        assertTrue(String.valueOf(result.get("message")).contains("不再展示"));
        assertEquals("expired", existing.getStatus());
        assertNotNull(existing.getExpiredAt());
        assertFalse(existing.getExpiredAt().isBefore(before));
        assertNotNull(existing.getUpdatedAt());
        verify(stageSummaryMapper).updateById(existing);
        verify(stageSummaryMapper, never()).insert(any(StageSummary.class));

        // 再次生成仍不足：保持过期状态，不重复修改旧记录
        Map<String, Object> again = service.generateSummary(userId, 7);
        assertEquals(Boolean.TRUE, again.get("oldSummaryExpired"));
        assertEquals(Boolean.FALSE, again.get("oldSummaryMarkedNow"));
        assertEquals(210L, again.get("expiredSummaryId"));
        assertTrue(String.valueOf(again.get("message")).contains("已处于过期状态"));
        verify(stageSummaryMapper, times(1)).updateById(existing);
    }

    @Test
    void unsupportedPeriodIsRejected() {
        BusinessException e = assertThrows(BusinessException.class,
                () -> service.generateSummary(userId, 10));
        assertEquals(400, e.getCode());
        assertTrue(e.getMessage().contains("近7天、近14天或近30天"));
        verify(exerciseRecordMapper, never()).selectList(any());
    }

    @Test
    void periodRangesAreCorrectFor7And30Days() {
        LocalDate today = LocalDate.now();
        when(exerciseRecordMapper.selectList(any())).thenReturn(List.of(
                exercise(1L, today, 20, "已完成", 3, 2),
                exercise(2L, today.minusDays(1), 10, "已完成", 3, 2),
                exercise(3L, today.minusDays(2), 15, "已完成", 3, 2)));
        stubInsertAssignId(100L);
        Map<String, Object> r7 = service.generateSummary(userId, 7);
        assertEquals(today.minusDays(6), r7.get("periodStart"));
        assertEquals(today, r7.get("periodEnd"));
        assertEquals(7, r7.get("periodDays"));

        when(exerciseRecordMapper.selectList(any())).thenReturn(List.of(
                exercise(1L, today, 20, "已完成", 3, 2),
                exercise(2L, today.minusDays(10), 10, "已完成", 3, 2),
                exercise(3L, today.minusDays(20), 15, "已完成", 3, 2)));
        when(stageSummaryMapper.selectOne(any())).thenReturn(null);
        Map<String, Object> r30 = service.generateSummary(userId, 30);
        assertEquals(today.minusDays(29), r30.get("periodStart"));
        assertEquals(today, r30.get("periodEnd"));
        assertEquals(30, r30.get("periodDays"));

        ArgumentCaptor<StageSummary> captor = ArgumentCaptor.forClass(StageSummary.class);
        verify(stageSummaryMapper, times(2)).insert(captor.capture());
        assertEquals(7, captor.getAllValues().get(0).getPeriodDays());
        assertEquals(30, captor.getAllValues().get(1).getPeriodDays());
    }

    @Test
    @SuppressWarnings("unchecked")
    void computesStructuredMetricsMetricsJsonAndSixSectionContent() throws Exception {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        when(exerciseRecordMapper.selectList(any())).thenReturn(
                List.of(
                        exercise(1L, yesterday, 20, "部分完成", 4, 5),
                        exercise(2L, today, 30, "已完成", 5, 3)),
                new ArrayList<>());
        when(discomfortRecordMapper.selectList(any())).thenReturn(
                List.of(
                        discomfort(11L, yesterday.atTime(9, 0), "左肩", "轻度", 2, "左肩酸胀"),
                        discomfort(10L, today.atTime(10, 0), "右膝外侧", "中度", 6, "上下楼疼痛"),
                        discomfort(12L, today.atTime(10, 0), "右膝外侧", "轻度", 4, "同时间较大ID")),
                new ArrayList<>());

        LocalDateTime now = LocalDateTime.now();
        // 风险预警按来源记录筛选，不按预警生成时间截断：
        // - 21 的预警生成时间在周期外（10 天前），但来源不适记录 #10 在周期内，应计入；
        // - 22 来源运动记录 #1 在周期内，应计入；
        // - 23 已关闭，不计入指标与数据依据；
        // - 24 虽然预警生成时间在周期内，但来源记录 #999 不在本周期记录中，不计入。
        when(riskService.alertsByPatient(anyLong())).thenReturn(List.of(
                alert(21L, "medium", "pending", now.minusDays(10), "补记旧记录升为中风险", "discomfort", 10L),
                alert(22L, "low", "pending", now, "低风险提示", "exercise", 1L),
                alert(23L, "high", "closed", now.minusHours(2), "已关闭的高风险", "discomfort", 11L),
                alert(24L, "high", "pending", now, "周期外记录的预警", "discomfort", 999L)));

        HelpRequest request = new HelpRequest();
        request.setId(7L);
        request.setPatientId(patientId);
        request.setTherapistId(9L);
        request.setStatus("serving");
        request.setCreatedAt(now.minusDays(1));
        HelpRequest oldRequest = new HelpRequest();
        oldRequest.setId(8L);
        oldRequest.setPatientId(patientId);
        oldRequest.setTherapistId(9L);
        oldRequest.setStatus("completed");
        oldRequest.setCreatedAt(now.minusDays(60));
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(request, oldRequest));

        Guidance guidance = new Guidance();
        guidance.setId(3L);
        guidance.setRequestId(7L);
        guidance.setTherapistId(9L);
        guidance.setContent("继续观察右膝反应，训练强度保持中等，如有肿胀及时联系。");
        guidance.setCreatedAt(now.minusDays(2));
        guidance.setUpdatedAt(now.minusDays(1));
        Guidance oldGuidance = new Guidance();
        oldGuidance.setId(4L);
        oldGuidance.setRequestId(8L);
        oldGuidance.setTherapistId(9L);
        oldGuidance.setContent("超出周期的已完成申请旧建议，不应引用");
        oldGuidance.setCreatedAt(now.minusDays(60));
        oldGuidance.setUpdatedAt(now.minusDays(60));
        when(guidanceMapper.selectOne(any())).thenReturn(guidance, oldGuidance);

        Therapist therapist = new Therapist();
        therapist.setId(9L);
        therapist.setUserId(5L);
        therapist.setTitle("主管康复师");
        when(therapistMapper.selectById(9L)).thenReturn(therapist);
        User tUser = new User();
        tUser.setId(5L);
        tUser.setRealName("李康复师");
        when(userMapper.selectById(5L)).thenReturn(tUser);

        stubInsertAssignId(100L);
        Map<String, Object> result = service.generateSummary(userId, 7);

        assertEquals(Boolean.TRUE, result.get("generated"));
        assertEquals(Boolean.FALSE, result.get("regenerated"));
        assertEquals(100L, result.get("id"));
        assertEquals("medium", result.get("riskLevel"));
        assertEquals("中风险", result.get("riskLevelText"));
        assertEquals(5, result.get("recordCount"));
        assertEquals("rule", result.get("generatedType"));

        ArgumentCaptor<StageSummary> captor = ArgumentCaptor.forClass(StageSummary.class);
        verify(stageSummaryMapper).insert(captor.capture());
        StageSummary saved = captor.getValue();
        assertEquals(patientId, saved.getPatientId());
        assertEquals(today.minusDays(6), saved.getPeriodStart());
        assertEquals(today, saved.getPeriodEnd());
        assertEquals(7, saved.getPeriodDays());
        assertEquals("medium", saved.getRiskLevel());
        assertEquals(5, saved.getRecordCount());
        assertEquals("rule", saved.getGeneratedType());
        assertNotNull(saved.getUpdatedAt());

        Map<String, Object> metrics = (Map<String, Object>) result.get("metrics");
        assertEquals(5, metrics.get("recordCount"));
        assertEquals(2, metrics.get("exerciseCount"));
        assertEquals(2, metrics.get("trainingDays"));
        assertEquals(50, metrics.get("totalDuration"));
        assertEquals(25.0, ((Number) metrics.get("avgDuration")).doubleValue(), 0.001);
        assertEquals(1, metrics.get("completedCount"));
        assertEquals(1, metrics.get("partialCount"));
        assertEquals(0, metrics.get("stoppedCount"));
        assertEquals(50.0, ((Number) metrics.get("completionRate")).doubleValue(), 0.001);
        assertEquals(4.0, ((Number) metrics.get("avgPainAfter")).doubleValue(), 0.001);
        assertEquals(-0.5, ((Number) metrics.get("painChange")).doubleValue(), 0.001);
        assertEquals(3, metrics.get("discomfortCount"));
        assertEquals(2, metrics.get("mildCount"));
        assertEquals(1, metrics.get("moderateCount"));
        assertEquals(0, metrics.get("severeCount"));
        assertEquals(1, metrics.get("moderateSevereCount"));
        assertEquals("右膝外侧", metrics.get("topBodyPart"));
        assertEquals(2, metrics.get("topBodyPartCount"));
        // 最近一次不适：同 occur_time 时按 id DESC，取 id=12
        Map<String, Object> latest = (Map<String, Object>) metrics.get("latestDiscomfort");
        assertEquals(12L, ((Number) latest.get("id")).longValue());
        assertEquals("右膝外侧", latest.get("bodyPart"));
        assertEquals("轻度", latest.get("severityText"));
        assertEquals(4, latest.get("painScore"));
        // 风险事件只统计未关闭的中/高风险
        assertEquals(1, metrics.get("riskEventCount"));
        assertEquals(0, metrics.get("riskHighCount"));
        assertEquals(1, metrics.get("riskMediumCount"));
        assertEquals(1, metrics.get("riskLowCount"));
        assertEquals(2, metrics.get("riskAlertCount"));
        assertEquals("medium", metrics.get("highestRiskLevel"));
        assertEquals("中风险", metrics.get("highestRiskLevelText"));
        Map<String, Object> latestRisk = (Map<String, Object>) metrics.get("latestRiskEvent");
        assertEquals(21L, ((Number) latestRisk.get("id")).longValue());
        // 数据依据与指标口径统一：只统计未关闭且来源记录在本周期内的预警（2 条，其中中/高风险事件 1 条）
        assertEquals("未关闭风险预警2条（按来源记录日期归入周期，中/高风险事件1条）", saved.getDataBasis()
                .split("；")[2]);
        assertFalse(saved.getDataBasis().contains("风险预警3条"));
        assertTrue(saved.getContent().contains("按来源记录日期纳入本周期统计"));
        assertTrue(saved.getContent().contains("已关闭预警不计入"));
        // 康复师建议过滤：serving 当前有效且在本周期内被引用；completed 旧建议被排除
        assertEquals(1, metrics.get("guidanceCount"));
        List<Map<String, Object>> guidances = (List<Map<String, Object>>) metrics.get("guidances");
        assertEquals(1, guidances.size());
        assertEquals("李康复师", guidances.get(0).get("therapistName"));
        assertEquals("本周期内且当前有效", guidances.get(0).get("scopeText"));
        // 趋势序列覆盖整个周期 7 天
        List<Map<String, Object>> trend = (List<Map<String, Object>>) metrics.get("trend");
        assertEquals(7, trend.size());
        assertEquals(today.minusDays(6).toString(), trend.get(0).get("date"));
        assertEquals(today.toString(), trend.get(6).get("date"));
        assertEquals(1, trend.get(6).get("exerciseCount"));
        assertEquals(2, trend.get(6).get("discomfortCount"));
        // 上一周期无记录时明确标记
        Map<String, Object> prev = (Map<String, Object>) metrics.get("previousPeriod");
        assertEquals(Boolean.FALSE, prev.get("hasData"));
        assertEquals(today.minusDays(13).toString(), prev.get("periodStart"));
        assertEquals(today.minusDays(7).toString(), prev.get("periodEnd"));

        // metrics_json 持久化并包含核心字段
        String json = saved.getMetricsJson();
        assertNotNull(json);
        assertTrue(json.contains("\"exerciseCount\":2"));
        assertTrue(json.contains("\"discomfortCount\":3"));
        assertTrue(json.contains("\"riskEventCount\":1"));
        assertTrue(json.contains("\"latestDiscomfort\""));
        assertTrue(json.contains("\"trend\""));

        String content = saved.getContent();
        assertTrue(content.length() <= 4000);
        for (String header : new String[]{"【一、本周期概况】", "【二、训练情况】", "【三、不适与风险】",
                "【四、与上一周期对比】", "【五、康复师建议】", "【六、下一步注意事项】"}) {
            assertTrue(content.contains(header), "缺少段落：" + header);
        }
        assertTrue(content.contains(today.minusDays(6) + " 至 " + today));
        assertTrue(content.contains("共纳入有效康复记录 5 条"));
        assertTrue(content.contains("运动 2 次"));
        assertTrue(content.contains("训练天数 2 天"));
        assertTrue(content.contains("累计时长 50 分钟"));
        assertTrue(content.contains("平均每次 25 分钟"));
        assertTrue(content.contains("已完成 1 次、部分完成 1 次"));
        assertTrue(content.contains("完成率 50%"));
        assertTrue(content.contains("平均训练后疼痛 4 分"));
        assertTrue(content.contains("-0.5 分"));
        assertTrue(content.contains("共记录不适 3 次"));
        assertTrue(content.contains("中度 1 次、重度 0 次"));
        assertTrue(content.contains("高频不适部位：右膝外侧（2 次）"));
        assertTrue(content.contains("最近一次不适："));
        assertTrue(content.contains("同时间较大ID"));
        assertTrue(content.contains("中/高风险事件 1 次"));
        assertTrue(content.contains("最高风险等级：中风险"));
        assertTrue(content.contains("最近一次风险提示（中风险"));
        assertTrue(content.contains("康复师：李康复师（主管康复师）"));
        assertTrue(content.contains("继续观察右膝反应"));
        assertFalse(content.contains("超出周期的已完成申请旧建议"));
        assertTrue(content.contains("上一周期（" + today.minusDays(13) + " 至 " + today.minusDays(7) + "）暂无有效康复记录"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void comparesWithPreviousPeriodFromDatabaseCounts() {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(6);
        LocalDate prevEnd = start.minusDays(1);
        LocalDate prevStart = prevEnd.minusDays(6);
        when(exerciseRecordMapper.selectList(any())).thenReturn(
                List.of(exercise(1L, today, 30, "已完成", 5, 4),
                        exercise(2L, today.minusDays(1), 20, "已完成", 4, 4),
                        exercise(3L, today.minusDays(2), 10, "部分完成", 3, 4)),
                List.of(exercise(9L, prevEnd, 15, "已完成", 5, 5)));
        when(discomfortRecordMapper.selectList(any())).thenReturn(new ArrayList<>(), new ArrayList<>());
        when(riskService.alertsByPatient(anyLong())).thenReturn(List.of(
                alert(31L, "low", "pending", LocalDateTime.now(), "低风险", "exercise", 1L),
                alert(32L, "high", "pending", prevEnd.atTime(12, 0), "上一周期高风险", "exercise", 9L)));
        stubInsertAssignId(101L);

        Map<String, Object> result = service.generateSummary(userId, 7);

        Map<String, Object> metrics = (Map<String, Object>) result.get("metrics");
        Map<String, Object> prev = (Map<String, Object>) metrics.get("previousPeriod");
        assertEquals(Boolean.TRUE, prev.get("hasData"));
        assertEquals(prevStart.toString(), prev.get("periodStart"));
        assertEquals(prevEnd.toString(), prev.get("periodEnd"));
        assertEquals(1, prev.get("exerciseCount"));
        assertEquals(15, prev.get("totalDuration"));
        assertEquals(1, prev.get("riskHighCount"));
        assertEquals("high", prev.get("highestRiskLevel"));
        Map<String, Object> delta = (Map<String, Object>) prev.get("delta");
        assertEquals(2.0, ((Number) delta.get("exerciseCount")).doubleValue(), 0.001);
        assertEquals(-1.0, ((Number) delta.get("riskEventCount")).doubleValue(), 0.001);

        ArgumentCaptor<StageSummary> captor = ArgumentCaptor.forClass(StageSummary.class);
        verify(stageSummaryMapper).insert(captor.capture());
        String content = captor.getValue().getContent();
        assertTrue(content.contains("上一周期（" + prevStart + " 至 " + prevEnd + "）共运动 1 次、记录不适 0 次"));
        assertTrue(content.contains("运动次数 3 次（较上一周期增加 2 次）"));
        assertTrue(content.contains("风险事件 0 次（较上一周期减少 1 次）"));
        assertTrue(content.contains("最高风险等级：低风险（上一周期：高风险）"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void regeneratingSamePeriodUpdatesExistingWithoutDuplicateRow() {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(13);
        when(exerciseRecordMapper.selectList(any())).thenReturn(List.of(
                exercise(1L, today, 20, "已完成", 3, 2),
                exercise(2L, today.minusDays(1), 25, "已完成", 3, 2)));
        when(discomfortRecordMapper.selectList(any())).thenReturn(List.of(
                discomfort(5L, today.atTime(8, 0), "右膝外侧", "轻度", 3, "轻微")));

        StageSummary existing = new StageSummary();
        existing.setId(200L);
        existing.setPatientId(patientId);
        existing.setPeriodStart(start);
        existing.setPeriodEnd(today);
        existing.setPeriodDays(14);
        existing.setContent("旧的内容");
        existing.setDataBasis("旧的依据");
        existing.setGeneratedType("rule");
        existing.setStatus("expired");
        existing.setExpiredAt(LocalDateTime.now().minusDays(1));
        existing.setCreatedAt(LocalDateTime.now().minusDays(2));
        existing.setUpdatedAt(LocalDateTime.now().minusDays(1));
        when(stageSummaryMapper.selectOne(any())).thenReturn(existing);

        Map<String, Object> result = service.generateSummary(userId, 14);

        assertEquals(Boolean.TRUE, result.get("generated"));
        assertEquals(Boolean.TRUE, result.get("regenerated"));
        assertEquals(Boolean.TRUE, result.get("updated"));
        assertEquals(200L, result.get("id"));
        assertEquals("active", result.get("status"));
        assertEquals(Boolean.FALSE, result.get("expired"));
        assertEquals(null, result.get("expiredAt"));
        assertTrue(String.valueOf(result.get("message")).contains("重新生成"));
        assertTrue(String.valueOf(result.get("message")).contains("更新原总结记录"));
        verify(stageSummaryMapper, never()).insert(any(StageSummary.class));
        ArgumentCaptor<StageSummary> captor = ArgumentCaptor.forClass(StageSummary.class);
        verify(stageSummaryMapper).updateById(captor.capture());
        StageSummary updated = captor.getValue();
        assertEquals(200L, updated.getId());
        assertEquals(3, updated.getRecordCount());
        assertEquals("rule", updated.getGeneratedType());
        // 曾因数据不足过期的同周期旧总结重新生成后恢复有效并清空过期时间
        assertEquals("active", updated.getStatus());
        assertEquals(null, updated.getExpiredAt());
        assertTrue(updated.getContent().startsWith("【一、本周期概况】"));
        assertFalse(updated.getContent().contains("旧的内容"));
        assertNotNull(updated.getMetricsJson());
        // 首次生成时间保留，更新时间刷新
        assertNotNull(updated.getCreatedAt());
        assertNotNull(updated.getUpdatedAt());
        // 新周期相同记录再次生成仍只更新同一条
        Map<String, Object> second = service.generateSummary(userId, 14);
        assertEquals(Boolean.TRUE, second.get("regenerated"));
        verify(stageSummaryMapper, times(2)).updateById(any(StageSummary.class));
        verify(stageSummaryMapper, never()).insert(any(StageSummary.class));
    }

    @Test
    void summariesQueryFiltersByPeriodDaysAndOrdersByPeriodEndDesc() {
        StageSummary s = new StageSummary();
        s.setId(5L);
        s.setPatientId(patientId);
        s.setPeriodStart(LocalDate.now().minusDays(6));
        s.setPeriodEnd(LocalDate.now());
        s.setPeriodDays(7);
        s.setContent("content");
        s.setRiskLevel("none");
        s.setRecordCount(3);
        s.setGeneratedType("rule");
        s.setStatus("active");
        when(stageSummaryMapper.selectList(any())).thenReturn(List.of(s));

        List<Map<String, Object>> list = service.summaries(userId, 7);

        assertEquals(1, list.size());
        assertEquals(7, list.get(0).get("periodDays"));
        assertEquals("无风险事件", list.get(0).get("riskLevelText"));
        assertEquals("active", list.get(0).get("status"));
        assertEquals(Boolean.FALSE, list.get(0).get("expired"));
        ArgumentCaptor<AbstractWrapper> captor = ArgumentCaptor.forClass(AbstractWrapper.class);
        verify(stageSummaryMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("period_days"));
        assertTrue(sql.contains("status"));
        assertTrue(sql.contains("ORDER BY period_end DESC"));
        assertTrue(captor.getValue().getParamNameValuePairs().values().contains(7));
        assertTrue(captor.getValue().getParamNameValuePairs().values().contains("active"));
    }

    @Test
    void summaryDetailRejectsOtherPatientsSummary() {
        StageSummary other = new StageSummary();
        other.setId(300L);
        other.setPatientId(999L);
        other.setContent("别人的总结");
        when(stageSummaryMapper.selectById(300L)).thenReturn(other);

        BusinessException e = assertThrows(BusinessException.class,
                () -> service.summaryDetail(userId, 300L));
        assertEquals(404, e.getCode());
        assertTrue(e.getMessage().contains("阶段总结不存在"));
    }

    @Test
    void summaryDetailReturnsOwnSummary() {
        StageSummary own = new StageSummary();
        own.setId(301L);
        own.setPatientId(patientId);
        own.setPeriodStart(LocalDate.now().minusDays(13));
        own.setPeriodEnd(LocalDate.now());
        own.setPeriodDays(14);
        own.setContent("【一、本周期概况】自己的总结");
        own.setRiskLevel("low");
        own.setRecordCount(4);
        own.setGeneratedType("rule");
        own.setStatus("active");
        when(stageSummaryMapper.selectById(301L)).thenReturn(own);

        Map<String, Object> detail = service.summaryDetail(userId, 301L);
        assertEquals(301L, detail.get("id"));
        assertEquals(14, detail.get("periodDays"));
        assertEquals("低风险", detail.get("riskLevelText"));
        assertEquals(4, detail.get("recordCount"));
        assertEquals("active", detail.get("status"));
        assertEquals("规则统计（未使用大模型）", detail.get("generatedTypeText"));
    }

    @Test
    void summaryDetailRejectsExpiredSummary() {
        StageSummary expired = new StageSummary();
        expired.setId(302L);
        expired.setPatientId(patientId);
        expired.setPeriodStart(LocalDate.now().minusDays(6));
        expired.setPeriodEnd(LocalDate.now());
        expired.setPeriodDays(7);
        expired.setContent("过期旧总结");
        expired.setGeneratedType("rule");
        expired.setStatus("expired");
        expired.setExpiredAt(LocalDateTime.now().minusMinutes(5));
        when(stageSummaryMapper.selectById(302L)).thenReturn(expired);

        BusinessException e = assertThrows(BusinessException.class,
                () -> service.summaryDetail(userId, 302L));
        assertEquals(404, e.getCode());
        assertTrue(e.getMessage().contains("已过期"));
        assertTrue(e.getMessage().contains("继续记录后重新生成"));
    }
}
