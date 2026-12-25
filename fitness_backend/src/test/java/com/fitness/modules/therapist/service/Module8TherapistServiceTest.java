package com.fitness.modules.therapist.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.common.BusinessException;
import com.fitness.entity.Authorization;
import com.fitness.entity.ChatSession;
import com.fitness.entity.DiscomfortRecord;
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
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模块8 康复师端单元测试：求助处理筛选排序、工作台待办/风险/服务中患者、
 * 患者详情整合（授权明细、记录趋势、指导历史、沟通入口），且不扩大授权边界。
 */
@ExtendWith(MockitoExtension.class)
class Module8TherapistServiceTest {

    @Mock private UserMapper userMapper;
    @Mock private PatientMapper patientMapper;
    @Mock private TherapistMapper therapistMapper;
    @Mock private HelpRequestMapper helpRequestMapper;
    @Mock private AuthorizationMapper authorizationMapper;
    @Mock private ChatSessionMapper chatSessionMapper;
    @Mock private GuidanceMapper guidanceMapper;
    @Mock private ExerciseRecordMapper exerciseRecordMapper;
    @Mock private DiscomfortRecordMapper discomfortRecordMapper;
    @Mock private DictMapper dictMapper;
    @Mock private RehabProfileSupport rehabProfileSupport;
    @Mock private RehabRecordSupport rehabRecordSupport;
    @Mock private RiskService riskService;
    @Mock private PatientService patientService;

    @InjectMocks private TherapistService therapistService;

    @BeforeAll
    static void initLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        for (Class<?> entity : List.of(HelpRequest.class, ChatSession.class, Authorization.class,
                Guidance.class, RiskAlert.class, ExerciseRecord.class, DiscomfortRecord.class)) {
            TableInfoHelper.initTableInfo(assistant, entity);
        }
    }

    @BeforeEach
    void setUp() {
        Therapist therapist = new Therapist();
        therapist.setId(9L);
        therapist.setUserId(3L);
        therapist.setAuditStatus("approved");
        lenient().when(therapistMapper.selectOne(any())).thenReturn(therapist);

        Patient patient = new Patient();
        patient.setId(5L);
        patient.setUserId(4L);
        lenient().when(patientMapper.selectById(5L)).thenReturn(patient);

        User pUser = new User();
        pUser.setId(4L);
        pUser.setRealName("患者甲");
        lenient().when(userMapper.selectById(4L)).thenReturn(pUser);

        User tUser = new User();
        tUser.setId(3L);
        tUser.setRealName("李康复");
        lenient().when(userMapper.selectById(3L)).thenReturn(tUser);

        lenient().when(guidanceMapper.selectOne(any())).thenReturn(null);
        lenient().when(guidanceMapper.selectList(any())).thenReturn(new ArrayList<>());
        lenient().when(authorizationMapper.selectList(any())).thenReturn(List.of(auth("basic")));
        lenient().when(riskService.alertsByHelpRequests(any())).thenReturn(new LinkedHashMap<>());
        lenient().when(riskService.therapistAlerts(any(), any())).thenReturn(new ArrayList<>());
    }

    private static Authorization auth(String type) {
        Authorization a = new Authorization();
        a.setRequestId(31L);
        a.setAuthType(type);
        return a;
    }

    private static Authorization revokedAuth(String type, LocalDateTime revokedAt) {
        Authorization a = auth(type);
        a.setRevokedAt(revokedAt);
        return a;
    }

    private static RiskAlert alert(String level) {
        RiskAlert a = new RiskAlert();
        a.setRiskLevel(level);
        a.setMessage("风险提示");
        return a;
    }

    private static HelpRequest request(Long id, String status, String urgency, LocalDateTime createdAt) {
        HelpRequest r = new HelpRequest();
        r.setId(id);
        r.setPatientId(5L);
        r.setTherapistId(9L);
        r.setStatus(status);
        r.setUrgency(urgency);
        r.setDescription("求助描述" + id);
        r.setCreatedAt(createdAt);
        return r;
    }

    @Test
    @SuppressWarnings("unchecked")
    void requestsSupportRiskAndUrgencyFiltersSortingAndDateValidation() {
        LocalDateTime base = LocalDateTime.of(2026, 12, 1, 10, 0);
        HelpRequest r1 = request(41L, "serving", "normal", base);
        HelpRequest r2 = request(42L, "serving", "emergency", base.plusDays(1));
        HelpRequest r3 = request(43L, "serving", "urgent", base.plusDays(2));
        HelpRequest r4 = request(44L, "pending", "normal", LocalDateTime.of(2025, 1, 1, 10, 0));
        HelpRequest r5 = request(45L, "serving", "normal", base.plusDays(3));
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(r1, r2, r3, r4, r5));

        Map<Long, RiskAlert> risks = new LinkedHashMap<>();
        risks.put(41L, alert("high"));
        risks.put(42L, alert("low"));
        risks.put(44L, alert("medium"));
        risks.put(45L, alert("high"));
        when(riskService.alertsByHelpRequests(any())).thenReturn(risks);

        // 默认按高风险优先，其次提交时间倒序
        List<Map<String, Object>> byRisk = therapistService.requests(3L, null, null, null, "risk", null, null);
        assertEquals(List.of(45L, 41L, 44L, 42L, 43L), ids(byRisk));

        // 只筛选高风险
        List<Map<String, Object>> highOnly = therapistService.requests(3L, null, "high", null, null, null, null);
        assertEquals(List.of(45L, 41L), ids(highOnly));

        // 筛选无关联风险
        List<Map<String, Object>> noneRisk = therapistService.requests(3L, null, "none", null, null, null, null);
        assertEquals(List.of(43L), ids(noneRisk));

        // 按提交时间升序
        List<Map<String, Object>> timeAsc = therapistService.requests(3L, null, null, null, "time_asc", null, null);
        assertEquals(List.of(44L, 41L, 42L, 43L, 45L), ids(timeAsc));

        // 按紧急程度优先：紧急 > 较急 > 普通（普通内部再按风险、时间）
        List<Map<String, Object>> urgencySort = therapistService.requests(3L, null, null, null, "urgency", null, null);
        assertEquals(List.of(42L, 43L, 45L, 41L, 44L), ids(urgencySort));

        // 状态/紧急程度/日期条件由 QueryWrapper 传入数据库
        therapistService.requests(3L, "pending", null, "urgent", "time_desc", "2026-12-01", "2026-12-31");
        ArgumentCaptor<LambdaQueryWrapper<HelpRequest>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(helpRequestMapper, org.mockito.Mockito.times(6)).selectList(captor.capture());
        LambdaQueryWrapper<HelpRequest> wrapper = captor.getValue();
        String segment = wrapper.getSqlSegment();
        assertTrue(segment.contains("status"));
        assertTrue(segment.contains("urgency"));
        assertTrue(segment.contains("created_at"));
        List<Object> values = new ArrayList<>(wrapper.getParamNameValuePairs().values());
        assertTrue(values.contains("pending"));
        assertTrue(values.contains("urgent"));
        assertTrue(values.contains(LocalDateTime.of(2026, 12, 1, 0, 0)));
        assertTrue(values.contains(LocalDateTime.of(2026, 12, 31, 23, 59, 59)));

        // 参数校验
        assertEquals(400, assertThrows(BusinessException.class,
                () -> therapistService.requests(3L, null, "bad", null, null, null, null)).getCode());
        assertEquals(400, assertThrows(BusinessException.class,
                () -> therapistService.requests(3L, null, null, "bad", null, null, null)).getCode());
        assertEquals(400, assertThrows(BusinessException.class,
                () -> therapistService.requests(3L, null, null, null, "bad", null, null)).getCode());
        assertEquals(400, assertThrows(BusinessException.class,
                () -> therapistService.requests(3L, null, null, null, null, "2026-12-31", "2026-12-01")).getCode());
        assertEquals(400, assertThrows(BusinessException.class,
                () -> therapistService.requests(3L, null, null, null, null, "2026/12/01", null)).getCode());
    }

    private static List<Long> ids(List<Map<String, Object>> rows) {
        return rows.stream().map(m -> ((Number) m.get("id")).longValue()).toList();
    }

    @Test
    @SuppressWarnings("unchecked")
    void homeHighlightsPendingRiskAndServingPatients() {
        LocalDateTime base = LocalDateTime.of(2026, 12, 1, 10, 0);
        HelpRequest pLow = request(51L, "pending", "normal", base);
        HelpRequest pHigh = request(52L, "pending", "urgent", base.plusHours(2));
        HelpRequest sEmergency = request(53L, "serving", "emergency", base);
        HelpRequest sNormal = request(54L, "serving", "normal", base.plusHours(1));
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(pLow, pHigh, sEmergency, sNormal));

        Map<Long, RiskAlert> risks = new LinkedHashMap<>();
        risks.put(51L, alert("low"));
        risks.put(52L, alert("high"));
        risks.put(53L, alert("medium"));
        when(riskService.alertsByHelpRequests(any())).thenReturn(risks);

        Map<String, Object> openHigh = new LinkedHashMap<>();
        openHigh.put("riskLevel", "high");
        openHigh.put("status", "help_requested");
        openHigh.put("patientName", "患者甲");
        openHigh.put("helpRequestId", 52L);
        openHigh.put("createdAt", base.plusHours(2));
        Map<String, Object> openMedium = new LinkedHashMap<>();
        openMedium.put("riskLevel", "medium");
        openMedium.put("status", "pending");
        openMedium.put("patientName", "患者甲");
        openMedium.put("createdAt", base);
        when(riskService.therapistAlerts(3L, "open")).thenReturn(new ArrayList<>(List.of(openHigh, openMedium)));

        Map<String, Object> result = therapistService.home(3L);

        Map<String, Object> stats = (Map<String, Object>) result.get("stats");
        assertEquals(2L, stats.get("pending"));
        assertEquals(2L, stats.get("serving"));
        assertEquals(1L, stats.get("patients"));
        assertEquals(2, ((Number) stats.get("riskOpen")).intValue());
        assertEquals(1L, stats.get("riskHigh"));
        assertEquals("李康复", result.get("therapistName"));

        List<Map<String, Object>> pendingList = (List<Map<String, Object>>) result.get("pendingList");
        assertEquals(List.of(52L, 51L), ids(pendingList));
        assertEquals("high", pendingList.get(0).get("riskLevel"));

        List<Map<String, Object>> servingList = (List<Map<String, Object>>) result.get("servingList");
        assertNotNull(servingList);
        assertEquals(List.of(53L, 54L), ids(servingList));
        assertEquals("emergency", servingList.get(0).get("urgency"));

        List<Map<String, Object>> riskList = (List<Map<String, Object>>) result.get("riskList");
        assertEquals(2, riskList.size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void patientDataIntegratesAuthItemsTrendsGuidanceHistoryAndChatWithoutExpandingScope() {
        LocalDateTime now = LocalDateTime.now();
        HelpRequest req = request(31L, "serving", "normal", now.minusDays(1));
        when(helpRequestMapper.selectById(31L)).thenReturn(req);

        LocalDateTime revokedAt = now.minusHours(3);
        when(authorizationMapper.selectList(any())).thenReturn(List.of(
                auth("basic"), auth("exercise"), auth("discomfort"),
                revokedAuth("ai_summary", revokedAt)));

        ExerciseRecord e1 = new ExerciseRecord();
        e1.setId(201L);
        e1.setExerciseDate(LocalDate.now().minusDays(2));
        e1.setDuration(20);
        e1.setPainBefore(5);
        e1.setPainAfter(4);
        ExerciseRecord e2 = new ExerciseRecord();
        e2.setId(202L);
        e2.setExerciseDate(LocalDate.now().minusDays(1));
        e2.setDuration(25);
        e2.setPainBefore(4);
        e2.setPainAfter(2);
        when(exerciseRecordMapper.selectList(any())).thenReturn(List.of(e2, e1));
        lenient().when(rehabRecordSupport.exerciseDisplay(any())).thenReturn("直腿抬高");

        DiscomfortRecord d1 = new DiscomfortRecord();
        d1.setId(301L);
        d1.setOccurTime(now.minusHours(20));
        d1.setPainScore(6);
        d1.setSeverity("moderate");
        d1.setBodyPart("knee");
        d1.setSymptomType("pain");
        when(discomfortRecordMapper.selectList(any())).thenReturn(List.of(d1));
        lenient().when(rehabRecordSupport.bodyPartDisplay(any())).thenReturn("膝关节");

        Map<String, Object> riskHistory = new LinkedHashMap<>();
        riskHistory.put("alerts", new ArrayList<>());
        when(riskService.patientRiskHistory(eq(5L), any(), any(), any())).thenReturn(riskHistory);

        Guidance g1 = new Guidance();
        g1.setId(1L);
        g1.setRequestId(31L);
        g1.setVersionNo(1);
        g1.setContent("第一版指导");
        g1.setCreatedAt(now.minusDays(1));
        Guidance g2 = new Guidance();
        g2.setId(2L);
        g2.setRequestId(31L);
        g2.setVersionNo(2);
        g2.setContent("第二版指导");
        g2.setCreatedAt(now.minusHours(2));
        g2.setUpdatedAt(now.minusHours(2));
        when(guidanceMapper.selectList(any())).thenReturn(List.of(g2, g1));
        when(guidanceMapper.selectOne(any())).thenReturn(g2);

        ChatSession session = new ChatSession();
        session.setId(7L);
        session.setRequestId(31L);
        session.setStatus("read_only");
        session.setClosedAt(now.minusMinutes(30));
        when(chatSessionMapper.selectOne(any())).thenReturn(session);

        Map<String, Object> result = therapistService.patientData(3L, 31L);

        // 授权范围未扩大：ai_summary 已撤销，不在 authTypes 中
        List<String> authTypes = (List<String>) result.get("authTypes");
        assertTrue(authTypes.contains("exercise"));
        assertTrue(authTypes.contains("discomfort"));
        assertTrue(!authTypes.contains("ai_summary"));
        assertEquals(Boolean.FALSE, result.get("authEditable"));

        // 授权明细
        List<Map<String, Object>> authItems = (List<Map<String, Object>>) result.get("authItems");
        assertEquals(4, authItems.size());
        Map<String, Object> basic = authItems.stream().filter(i -> "basic".equals(i.get("authType"))).findFirst().orElseThrow();
        assertEquals(Boolean.TRUE, basic.get("active"));
        assertEquals(Boolean.FALSE, basic.get("revocable"));
        Map<String, Object> aiSummary = authItems.stream().filter(i -> "ai_summary".equals(i.get("authType"))).findFirst().orElseThrow();
        assertEquals(Boolean.FALSE, aiSummary.get("active"));
        assertEquals(revokedAt, aiSummary.get("revokedAt"));

        // 记录趋势：仅基于已授权且在窗口内的运动/不适记录
        Map<String, Object> data = (Map<String, Object>) result.get("data");
        Map<String, Object> trends = (Map<String, Object>) data.get("trends");
        assertEquals(Boolean.TRUE, trends.get("exerciseAuthorized"));
        assertEquals(Boolean.TRUE, trends.get("discomfortAuthorized"));
        Map<String, Object> exTrend = (Map<String, Object>) trends.get("exercise");
        assertEquals(2, exTrend.get("count"));
        assertEquals(2, exTrend.get("days"));
        assertEquals(45L, ((Number) exTrend.get("totalDuration")).longValue());
        assertEquals(3.0, ((Number) exTrend.get("avgPainAfter")).doubleValue(), 0.001);
        assertEquals(2, ((List<?>) exTrend.get("painPoints")).size());
        Map<String, Object> disTrend = (Map<String, Object>) trends.get("discomfort");
        assertEquals(1, disTrend.get("count"));
        assertEquals(6.0, ((Number) disTrend.get("avgPainScore")).doubleValue(), 0.001);
        assertEquals(6, disTrend.get("maxPainScore"));
        assertEquals(1, disTrend.get("moderateSevereCount"));

        // 阶段总结未授权仍不泄露
        assertEquals(Boolean.FALSE, data.get("aiSummaryAuthorized"));
        assertNull(data.get("stageSummaries"));

        // 指导历史版本
        List<Map<String, Object>> versions = (List<Map<String, Object>>) result.get("guidanceVersions");
        assertEquals(2, versions.size());
        assertEquals(2, versions.get(0).get("versionNo"));
        assertEquals("第二版指导", versions.get(0).get("content"));
        Map<String, Object> latest = (Map<String, Object>) result.get("latestGuidance");
        assertEquals(2, latest.get("versionNo"));
        assertEquals(Boolean.TRUE, result.get("guidanceEditable"));

        // 沟通入口信息（只读会话）
        Map<String, Object> chat = (Map<String, Object>) result.get("chatSession");
        assertNotNull(chat);
        assertEquals(7L, chat.get("id"));
        assertEquals(Boolean.TRUE, chat.get("readOnly"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void patientDataTrendsRespectRevokedAuthorization() {
        LocalDateTime now = LocalDateTime.now();
        HelpRequest req = request(31L, "serving", "normal", now.minusDays(1));
        when(helpRequestMapper.selectById(31L)).thenReturn(req);
        // 仅撤销后的运动记录授权：仍在 authItems 显示已撤销，但不加载运动记录、不计算运动趋势
        when(authorizationMapper.selectList(any())).thenReturn(List.of(
                auth("basic"), revokedAuth("exercise", now.minusHours(1))));

        Map<String, Object> result = therapistService.patientData(3L, 31L);

        Map<String, Object> data = (Map<String, Object>) result.get("data");
        Map<String, Object> trends = (Map<String, Object>) data.get("trends");
        assertEquals(Boolean.FALSE, trends.get("exerciseAuthorized"));
        assertEquals(Boolean.FALSE, trends.get("discomfortAuthorized"));
        assertNull(trends.get("exercise"));
        assertNull(trends.get("discomfort"));
        assertNull(data.get("exercises"));
        assertNull(data.get("discomforts"));
        List<Map<String, Object>> authItems = (List<Map<String, Object>>) result.get("authItems");
        Map<String, Object> exerciseItem = authItems.stream().filter(i -> "exercise".equals(i.get("authType"))).findFirst().orElseThrow();
        assertEquals(Boolean.FALSE, exerciseItem.get("active"));
        assertNotNull(exerciseItem.get("revokedAt"));
        verify(exerciseRecordMapper, org.mockito.Mockito.never()).selectList(any());
        verify(discomfortRecordMapper, org.mockito.Mockito.never()).selectList(any());
    }
}
