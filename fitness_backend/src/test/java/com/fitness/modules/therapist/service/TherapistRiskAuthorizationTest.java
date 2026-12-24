package com.fitness.modules.therapist.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.common.BusinessException;
import com.fitness.entity.ChatMessage;
import com.fitness.entity.Authorization;
import com.fitness.entity.ChatSession;
import com.fitness.entity.DiscomfortRecord;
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
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模块4/6 康复师查看患者风险历史与患者数据的授权测试：
 * 只有存在服务中/已完成的服务关系，且申请授权了对应数据时才可查看；
 * 待处理、已拒绝、已撤回或与患者无服务关系的康复师一律拒绝；
 * 授权撤销后立即失效，方案 A 时间窗口为 [提交前30天, 完成时间或当前]。
 */
@ExtendWith(MockitoExtension.class)
class TherapistRiskAuthorizationTest {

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
        for (Class<?> entity : List.of(HelpRequest.class, ChatSession.class, Authorization.class, ChatMessage.class)) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), entity.getSimpleName()), entity);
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
    }

    private static HelpRequest request(String status) {
        HelpRequest r = new HelpRequest();
        r.setId(31L);
        r.setPatientId(5L);
        r.setTherapistId(9L);
        r.setStatus(status);
        return r;
    }

    private static Authorization auth(String type) {
        Authorization a = new Authorization();
        a.setRequestId(31L);
        a.setAuthType(type);
        return a;
    }

    private static Authorization revokedAuth(String type) {
        Authorization a = auth(type);
        a.setRevokedAt(LocalDateTime.now().minusHours(1));
        return a;
    }

    private void forbidden() {
        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.patientRiskHistory(3L, 5L));
        assertEquals(403, e.getCode());
        verify(riskService, never()).patientRiskHistory(any(), any(), any(), any());
    }

    @Test
    void pendingRequestCannotViewPatientRiskHistory() {
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(request("pending")));
        forbidden();
    }

    @Test
    void rejectedRequestCannotViewPatientRiskHistory() {
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(request("rejected")));
        forbidden();
    }

    @Test
    void withdrawnRequestCannotViewPatientRiskHistory() {
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(request("withdrawn")));
        forbidden();
    }

    @Test
    void therapistWithoutAnyRequestCannotViewPatientRiskHistory() {
        when(helpRequestMapper.selectList(any())).thenReturn(List.of());
        forbidden();
    }

    @Test
    void servingRequestWithoutRecordAuthorizationCannotViewPatientRiskHistory() {
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(request("serving")));
        when(authorizationMapper.selectList(any())).thenReturn(List.of(auth("basic")));
        forbidden();
    }

    @Test
    void revokedAuthorizationCannotViewPatientRiskHistory() {
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(request("serving")));
        when(authorizationMapper.selectList(any())).thenReturn(List.of(auth("basic"), revokedAuth("exercise")));
        forbidden();
    }

    @Test
    @SuppressWarnings("unchecked")
    void servingRequestUsesOnlyAuthorizedSourceTypesAndThirtyDayWindow() {
        LocalDateTime created = LocalDateTime.now().minusDays(2);
        HelpRequest req = request("serving");
        req.setCreatedAt(created);
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(req));
        when(authorizationMapper.selectList(any())).thenReturn(List.of(auth("basic"), auth("discomfort")));
        when(riskService.patientRiskHistory(eq(5L), any(), any(), any())).thenReturn(new LinkedHashMap<>());

        LocalDateTime before = LocalDateTime.now().minusSeconds(1);
        therapistService.patientRiskHistory(3L, 5L);
        LocalDateTime after = LocalDateTime.now().plusSeconds(1);

        ArgumentCaptor<Collection<String>> typesCaptor = ArgumentCaptor.forClass(Collection.class);
        ArgumentCaptor<LocalDateTime> fromCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> toCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(riskService).patientRiskHistory(eq(5L), typesCaptor.capture(), fromCaptor.capture(), toCaptor.capture());
        assertEquals(Set.of(RiskService.SOURCE_DISCOMFORT), new HashSet<>(typesCaptor.getValue()));
        assertEquals(created.minusDays(30), fromCaptor.getValue());
        assertNotNull(toCaptor.getValue());
        assertFalse(toCaptor.getValue().isBefore(before));
        assertFalse(toCaptor.getValue().isAfter(after));
    }

    @Test
    @SuppressWarnings("unchecked")
    void completedRequestStillAllowsAuthorizedRiskHistoryWithinCompletionWindow() {
        LocalDateTime created = LocalDateTime.now().minusDays(10);
        LocalDateTime completedAt = created.plusDays(3);
        HelpRequest req = request("completed");
        req.setCreatedAt(created);
        req.setCompletedAt(completedAt);
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(req));
        when(authorizationMapper.selectList(any())).thenReturn(List.of(auth("exercise")));
        Map<String, Object> history = new LinkedHashMap<>();
        Map<String, Object> alert = new LinkedHashMap<>();
        alert.put("id", 77L);
        history.put("alerts", List.of(alert));
        when(riskService.patientRiskHistory(eq(5L), any(), any(), any())).thenReturn(history);

        Map<String, Object> result = therapistService.patientRiskHistory(3L, 5L);

        assertEquals(1, result.get("total"));
        List<Map<String, Object>> alerts = (List<Map<String, Object>>) result.get("alerts");
        assertEquals(1, alerts.size());
        assertEquals(77L, alerts.get(0).get("id"));
        assertEquals(completedAt, result.get("windowEnd"));
        assertEquals(created.minusDays(30), result.get("windowStart"));
        ArgumentCaptor<LocalDateTime> toCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(riskService).patientRiskHistory(eq(5L), any(), any(), toCaptor.capture());
        assertEquals(completedAt, toCaptor.getValue());
    }

    @Test
    @SuppressWarnings("unchecked")
    void patientDataWithoutAiSummaryAuthorizationDoesNotLeakSummaries() {
        HelpRequest request = request("serving");
        request.setCreatedAt(LocalDateTime.now().minusDays(1));
        when(helpRequestMapper.selectById(31L)).thenReturn(request);
        when(authorizationMapper.selectList(any())).thenReturn(List.of(auth("basic"), auth("exercise")));
        User pUser = new User();
        pUser.setRealName("患者甲");
        when(userMapper.selectById(4L)).thenReturn(pUser);
        when(riskService.patientRiskHistory(eq(5L), any(), any(), any())).thenReturn(new LinkedHashMap<>());

        Map<String, Object> result = therapistService.patientData(3L, 31L);

        Map<String, Object> data = (Map<String, Object>) result.get("data");
        assertEquals(Boolean.FALSE, data.get("aiSummaryAuthorized"));
        assertNull(data.get("stageSummaries"));
        assertTrue(String.valueOf(data.get("aiSummaryNotice")).contains("未授权"));
        verify(patientService, never()).summariesForPatient(any());
        // 阶段总结授权文案随授权范围返回
        assertEquals("基本资料（含康复档案）、运动记录", result.get("request") instanceof Map
                ? ((Map<String, Object>) result.get("request")).get("authScope") : null);
        assertNotNull(result.get("windowStart"));
        assertNotNull(result.get("windowEnd"));
        assertTrue(String.valueOf(result.get("authRuleText")).contains("提交前30天"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void patientDataWithAiSummaryAuthorizationReturnsStageSummaries() {
        HelpRequest request = request("serving");
        when(helpRequestMapper.selectById(31L)).thenReturn(request);
        when(authorizationMapper.selectList(any())).thenReturn(List.of(auth("basic"), auth("ai_summary")));
        User pUser = new User();
        pUser.setRealName("患者甲");
        when(userMapper.selectById(4L)).thenReturn(pUser);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("id", 100L);
        summary.put("content", "总结正文");
        when(patientService.summariesForPatient(5L)).thenReturn(List.of(summary));

        Map<String, Object> result = therapistService.patientData(3L, 31L);

        Map<String, Object> data = (Map<String, Object>) result.get("data");
        assertEquals(Boolean.TRUE, data.get("aiSummaryAuthorized"));
        List<Map<String, Object>> summaries = (List<Map<String, Object>>) data.get("stageSummaries");
        assertEquals(1, summaries.size());
        assertEquals(100L, summaries.get(0).get("id"));
        assertTrue(String.valueOf(data.get("aiSummaryNotice")).contains("共 1 条"));
        verify(patientService).summariesForPatient(5L);
        assertEquals("基本资料（含康复档案）、阶段总结",
                ((Map<String, Object>) result.get("request")).get("authScope"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void completedRequestDataWindowStopsAtCompletionAndHidesLaterSummaries() {
        LocalDateTime created = LocalDateTime.now().minusDays(5);
        LocalDateTime completedAt = LocalDateTime.now().minusDays(1);
        HelpRequest request = request("completed");
        request.setCreatedAt(created);
        request.setCompletedAt(completedAt);
        when(helpRequestMapper.selectById(31L)).thenReturn(request);
        when(authorizationMapper.selectList(any())).thenReturn(
                List.of(auth("basic"), auth("exercise"), auth("discomfort"), auth("ai_summary")));
        User pUser = new User();
        pUser.setRealName("患者甲");
        when(userMapper.selectById(4L)).thenReturn(pUser);
        when(riskService.patientRiskHistory(eq(5L), any(), any(), any())).thenReturn(new LinkedHashMap<>());

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("id", 201L);
        before.put("content", "完成前总结");
        before.put("updatedAt", completedAt.minusHours(2));
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("id", 202L);
        after.put("content", "完成后新增总结");
        after.put("updatedAt", completedAt.plusHours(2));
        when(patientService.summariesForPatient(5L)).thenReturn(new ArrayList<>(List.of(after, before)));

        Map<String, Object> result = therapistService.patientData(3L, 31L);

        assertEquals(completedAt, result.get("windowEnd"));
        assertEquals(created.minusDays(30), result.get("windowStart"));
        Map<String, Object> data = (Map<String, Object>) result.get("data");
        List<Map<String, Object>> summaries = (List<Map<String, Object>>) data.get("stageSummaries");
        assertEquals(1, summaries.size());
        assertEquals(201L, summaries.get(0).get("id"));

        ArgumentCaptor<LocalDateTime> fromCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> toCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(riskService, times(2)).patientRiskHistory(eq(5L), any(), fromCaptor.capture(), toCaptor.capture());
        for (LocalDateTime to : toCaptor.getAllValues()) {
            assertEquals(completedAt, to);
        }
        for (LocalDateTime from : fromCaptor.getAllValues()) {
            assertEquals(created.minusDays(30), from);
        }
    }

    @Test
    void pendingRequestCannotViewPatientData() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("pending"));
        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.patientData(3L, 31L));
        assertEquals(403, e.getCode());
        verify(patientService, never()).summariesForPatient(any());
    }

    @Test
    void withdrawnRequestCannotViewPatientData() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("withdrawn"));
        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.patientData(3L, 31L));
        assertEquals(403, e.getCode());
        verify(patientService, never()).summariesForPatient(any());
    }

    // ================= 模块6：状态机与指导建议版本 =================

    @Test
    @SuppressWarnings("unchecked")
    void acceptMovesPendingToServingAndCreatesChatSession() {
        HelpRequest req = request("pending");
        when(helpRequestMapper.selectById(31L)).thenReturn(req);
        when(helpRequestMapper.update(isNull(), any())).thenReturn(1);

        Map<String, Object> result = therapistService.accept(3L, 31L);

        assertEquals("serving", result.get("status"));
        ArgumentCaptor<LambdaUpdateWrapper<HelpRequest>> wrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(helpRequestMapper).update(isNull(), wrapperCaptor.capture());
        assertNotNull(wrapperCaptor.getValue().getSqlSet());
        assertTrue(wrapperCaptor.getValue().getSqlSet().contains("status"));
        assertTrue(wrapperCaptor.getValue().getSqlSegment().contains("status"));
        assertTrue(wrapperCaptor.getValue().getParamNameValuePairs().values().contains("pending"));
        assertTrue(wrapperCaptor.getValue().getParamNameValuePairs().values().contains("serving"));
        verify(helpRequestMapper, never()).updateById(any(HelpRequest.class));
        ArgumentCaptor<ChatSession> sessionCaptor = ArgumentCaptor.forClass(ChatSession.class);
        verify(chatSessionMapper).insert(sessionCaptor.capture());
        assertEquals(31L, sessionCaptor.getValue().getRequestId());
        assertEquals("active", sessionCaptor.getValue().getStatus());
    }

    @Test
    void acceptRejectsNonPendingOrWithdrawnRequest() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("withdrawn"));
        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.accept(3L, 31L));
        assertEquals(409, e.getCode());
        verify(helpRequestMapper, never()).updateById(any(HelpRequest.class));
    }

    @Test
    void rejectOnlyAllowedFromPending() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("serving"));
        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.reject(3L, 31L, "不符合范围"));
        assertEquals(409, e.getCode());
        verify(helpRequestMapper, never()).updateById(any(HelpRequest.class));
    }

    @Test
    void completeOnlyAllowedFromServing() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("pending"));
        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.complete(3L, 31L));
        assertEquals(409, e.getCode());
        verify(helpRequestMapper, never()).updateById(any(HelpRequest.class));
    }

    @Test
    void acceptRejectsOtherTherapistsRequest() {
        HelpRequest req = request("pending");
        req.setTherapistId(77L);
        when(helpRequestMapper.selectById(31L)).thenReturn(req);
        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.accept(3L, 31L));
        assertEquals(404, e.getCode());
        verify(helpRequestMapper, never()).updateById(any(HelpRequest.class));
    }

    @Test
    void saveGuidanceInsertsNewVersionInsteadOfOverwriting() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("serving"));
        when(helpRequestMapper.update(isNull(), any())).thenReturn(1);
        Guidance latest = new Guidance();
        latest.setId(10L);
        latest.setRequestId(31L);
        latest.setVersionNo(2);
        latest.setContent("旧版建议");
        when(guidanceMapper.selectOne(any())).thenReturn(latest);

        Map<String, Object> saved = therapistService.saveGuidance(3L, 31L, "新版建议");

        assertEquals(3, saved.get("versionNo"));
        assertEquals("新版建议", saved.get("content"));
        ArgumentCaptor<Guidance> captor = ArgumentCaptor.forClass(Guidance.class);
        verify(guidanceMapper).insert(captor.capture());
        assertEquals(3, captor.getValue().getVersionNo());
        assertEquals("新版建议", captor.getValue().getContent());
        verify(guidanceMapper, never()).updateById(any(Guidance.class));
    }

    @Test
    void saveGuidanceForbiddenAfterCompletion() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("completed"));
        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.saveGuidance(3L, 31L, "完成后修改"));
        assertEquals(409, e.getCode());
        verify(guidanceMapper, never()).insert(any(Guidance.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void requestDetailReturnsAuthorizationHistoryAndGuidanceVersions() {
        HelpRequest req = request("serving");
        when(helpRequestMapper.selectById(31L)).thenReturn(req);
        when(authorizationMapper.selectList(any())).thenReturn(
                List.of(auth("basic"), auth("exercise"), revokedAuth("discomfort")));
        when(riskService.alertsByHelpRequests(any())).thenReturn(new LinkedHashMap<>());
        Guidance v2 = new Guidance();
        v2.setId(12L);
        v2.setRequestId(31L);
        v2.setVersionNo(2);
        v2.setContent("第二版");
        Guidance v1 = new Guidance();
        v1.setId(11L);
        v1.setRequestId(31L);
        v1.setVersionNo(1);
        v1.setContent("第一版");
        when(guidanceMapper.selectList(any())).thenReturn(List.of(v2, v1));

        Map<String, Object> detail = therapistService.requestDetail(3L, 31L);

        assertEquals(Boolean.TRUE, detail.get("guidanceEditable"));
        assertEquals(Boolean.FALSE, detail.get("authEditable"));
        List<Map<String, Object>> versions = (List<Map<String, Object>>) detail.get("guidanceVersions");
        assertEquals(2, versions.size());
        assertEquals(2, versions.get(0).get("versionNo"));
        assertEquals("第二版", ((Map<String, Object>) detail.get("latestGuidance")).get("content"));
        List<Map<String, Object>> authItems = (List<Map<String, Object>>) detail.get("authItems");
        assertEquals(4, authItems.size());
        Map<String, Object> discomfort = authItems.stream()
                .filter(i -> "discomfort".equals(i.get("authType"))).findFirst().orElseThrow();
        assertEquals(Boolean.FALSE, discomfort.get("active"));
        assertNotNull(discomfort.get("revokedAt"));
        Map<String, Object> basic = authItems.stream()
                .filter(i -> "basic".equals(i.get("authType"))).findFirst().orElseThrow();
        assertEquals(Boolean.TRUE, basic.get("active"));
        assertEquals(Boolean.FALSE, basic.get("revocable"));
    }

    // ================= 模块6修复：原子状态机、拒绝原因必填、指导冲突重试、关联标识隐藏 =================

    @Test
    void acceptReturnsStateChangedWhenAtomicUpdateLosesRace() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("pending"));
        when(helpRequestMapper.update(isNull(), any())).thenReturn(0);

        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.accept(3L, 31L));

        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("状态已变化"));
        verify(chatSessionMapper, never()).insert(any(ChatSession.class));
    }

    @Test
    void acceptIgnoresDuplicateChatSessionUniqueKey() {
        HelpRequest req = request("pending");
        when(helpRequestMapper.selectById(31L)).thenReturn(req);
        when(helpRequestMapper.update(isNull(), any())).thenReturn(1);
        doThrow(new DuplicateKeyException("uk_session_request"))
                .when(chatSessionMapper).insert(any(ChatSession.class));

        Map<String, Object> result = therapistService.accept(3L, 31L);

        assertEquals("serving", result.get("status"));
        verify(chatSessionMapper, times(1)).insert(any(ChatSession.class));
    }

    @Test
    void rejectRequiresNonBlankReason() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("pending"));

        BusinessException blank = assertThrows(BusinessException.class,
                () -> therapistService.reject(3L, 31L, "   "));
        BusinessException empty = assertThrows(BusinessException.class,
                () -> therapistService.reject(3L, 31L, null));

        assertEquals(400, blank.getCode());
        assertTrue(blank.getMessage().contains("请填写拒绝原因"));
        assertEquals(400, empty.getCode());
        verify(helpRequestMapper, never()).update(isNull(), any());
        verify(riskService, never()).revertHelpRequest(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectMovesPendingToRejectedWithReasonAndRevertsRiskAlert() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("pending"));
        when(helpRequestMapper.update(isNull(), any())).thenReturn(1);

        Map<String, Object> result = therapistService.reject(3L, 31L, "  暂不接诊该类问题  ");

        assertEquals("rejected", result.get("status"));
        assertEquals("暂不接诊该类问题", result.get("rejectReason"));
        ArgumentCaptor<LambdaUpdateWrapper<HelpRequest>> wrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(helpRequestMapper).update(isNull(), wrapperCaptor.capture());
        assertTrue(wrapperCaptor.getValue().getSqlSegment().contains("status"));
        assertTrue(wrapperCaptor.getValue().getParamNameValuePairs().values().contains("pending"));
        assertTrue(wrapperCaptor.getValue().getParamNameValuePairs().values().contains("rejected"));
        assertTrue(wrapperCaptor.getValue().getParamNameValuePairs().values().contains("暂不接诊该类问题"));
        verify(riskService).revertHelpRequest(31L);
    }

    @Test
    void rejectReturnsStateChangedWhenAtomicUpdateLosesRace() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("pending"));
        when(helpRequestMapper.update(isNull(), any())).thenReturn(0);

        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.reject(3L, 31L, "不符合服务范围"));

        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("状态已变化"));
        verify(riskService, never()).revertHelpRequest(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void completeMovesServingToCompletedAndMakesChatReadOnly() {
        HelpRequest req = request("serving");
        req.setPatientId(5L);
        when(helpRequestMapper.selectById(31L)).thenReturn(req);
        when(helpRequestMapper.update(isNull(), any())).thenReturn(1);
        ChatSession session = new ChatSession();
        session.setId(21L);
        session.setRequestId(31L);
        session.setStatus("active");
        when(chatSessionMapper.selectOne(any())).thenReturn(session);
        when(chatSessionMapper.update(isNull(), any())).thenReturn(1);

        Map<String, Object> result = therapistService.complete(3L, 31L);

        assertEquals("completed", result.get("status"));
        ArgumentCaptor<LambdaUpdateWrapper<ChatSession>> sessionCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(chatSessionMapper).update(isNull(), sessionCaptor.capture());
        assertTrue(sessionCaptor.getValue().getSqlSet().contains("status"));
        assertTrue(sessionCaptor.getValue().getSqlSet().contains("closed_at"));
        assertTrue(sessionCaptor.getValue().getSqlSegment().contains("status"));
        assertTrue(sessionCaptor.getValue().getParamNameValuePairs().values().contains("active"));
        assertTrue(sessionCaptor.getValue().getParamNameValuePairs().values().contains("read_only"));
        verify(riskService).completeHelpRequest(31L, 3L);
    }

    @Test
    void completeReturnsStateChangedWhenAtomicUpdateLosesRace() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("serving"));
        when(helpRequestMapper.update(isNull(), any())).thenReturn(0);

        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.complete(3L, 31L));

        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("状态已变化"));
        verify(chatSessionMapper, never()).update(isNull(), any());
        verify(riskService, never()).completeHelpRequest(any(), any());
    }

    @Test
    void saveGuidanceRetriesOnVersionConflictAndIncrements() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("serving"));
        when(helpRequestMapper.update(isNull(), any())).thenReturn(1);
        Guidance v2 = new Guidance();
        v2.setId(10L);
        v2.setRequestId(31L);
        v2.setVersionNo(2);
        v2.setContent("第二版");
        Guidance v3 = new Guidance();
        v3.setId(11L);
        v3.setRequestId(31L);
        v3.setVersionNo(3);
        v3.setContent("第三版");
        when(guidanceMapper.selectOne(any())).thenReturn(v2, v3);
        doThrow(new DuplicateKeyException("uk_guidance_request_version"))
                .doAnswer(inv -> {
                    Guidance g = inv.getArgument(0);
                    g.setId(105L);
                    return 1;
                })
                .when(guidanceMapper).insert(any(Guidance.class));

        Map<String, Object> saved = therapistService.saveGuidance(3L, 31L, "第四版");

        assertEquals(4, saved.get("versionNo"));
        assertEquals("第四版", saved.get("content"));
        verify(guidanceMapper, times(2)).insert(any(Guidance.class));
        verify(guidanceMapper, times(2)).selectOne(any());
    }

    @Test
    void saveGuidanceReturnsFriendlyConflictAfterMaxRetries() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("serving"));
        when(helpRequestMapper.update(isNull(), any())).thenReturn(1);
        Guidance latest = new Guidance();
        latest.setRequestId(31L);
        latest.setVersionNo(2);
        when(guidanceMapper.selectOne(any())).thenReturn(latest);
        doThrow(new DuplicateKeyException("uk_guidance_request_version"))
                .when(guidanceMapper).insert(any(Guidance.class));

        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.saveGuidance(3L, 31L, "冲突版本"));

        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("指导建议版本保存冲突"));
        assertTrue(e.getMessage().contains("稍后重试"));
        verify(guidanceMapper, times(5)).insert(any(Guidance.class));
    }

    @Test
    void saveGuidanceReturnsStateChangedWhenServingConditionLockFails() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("serving"));
        when(helpRequestMapper.update(isNull(), any())).thenReturn(0);

        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.saveGuidance(3L, 31L, "状态已变化"));

        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("状态已变化"));
        verify(guidanceMapper, never()).selectOne(any());
        verify(guidanceMapper, never()).insert(any(Guidance.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void revokedAiSummaryHidesSummaryIdInTherapistListAndDetail() {
        HelpRequest req = request("serving");
        req.setSummaryId(88L);
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(req));
        when(helpRequestMapper.selectById(31L)).thenReturn(req);
        when(authorizationMapper.selectList(any())).thenReturn(List.of(auth("basic"), revokedAuth("ai_summary")));
        when(riskService.alertsByHelpRequests(any())).thenReturn(new LinkedHashMap<>());
        when(guidanceMapper.selectOne(any())).thenReturn(null);
        when(guidanceMapper.selectList(any())).thenReturn(List.of());

        List<Map<String, Object>> list = therapistService.requests(3L, null);
        Map<String, Object> detail = therapistService.requestDetail(3L, 31L);

        assertEquals(1, list.size());
        assertFalse(list.get(0).containsKey("summaryId"));
        assertFalse(detail.containsKey("summaryId"));
        assertTrue(!detail.containsKey("linkedSummary"));
        verify(patientService, never()).summariesForPatient(any());
    }

    @Test
    void authorizedAiSummaryStillReturnsSummaryIdForServingRequest() {
        HelpRequest req = request("serving");
        req.setSummaryId(88L);
        when(helpRequestMapper.selectById(31L)).thenReturn(req);
        when(authorizationMapper.selectList(any())).thenReturn(List.of(auth("basic"), auth("ai_summary")));
        when(riskService.alertsByHelpRequests(any())).thenReturn(new LinkedHashMap<>());
        when(guidanceMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> detail = therapistService.requestDetail(3L, 31L);

        assertEquals(88L, detail.get("summaryId"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void revokedExerciseAndAiSummaryHideLinkedIdentifiersAndRiskAlert() {
        HelpRequest req = request("serving");
        req.setCreatedAt(LocalDateTime.now().minusDays(1));
        req.setSummaryId(88L);
        RiskAlert alert = new RiskAlert();
        alert.setId(77L);
        alert.setSourceType(RiskService.SOURCE_EXERCISE);
        alert.setRiskLevel("high");
        alert.setMessage("风险消息");
        alert.setStatus("open");
        alert.setCreatedAt(LocalDateTime.now());
        Map<Long, RiskAlert> alertMap = new LinkedHashMap<>();
        alertMap.put(31L, alert);

        when(helpRequestMapper.selectById(31L)).thenReturn(req);
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(req));
        when(authorizationMapper.selectList(any())).thenReturn(List.of(
                auth("basic"), auth("discomfort"), revokedAuth("exercise"), revokedAuth("ai_summary")));
        when(riskService.alertsByHelpRequests(any())).thenReturn(alertMap);
        when(guidanceMapper.selectOne(any())).thenReturn(null);
        User pUser = new User();
        pUser.setRealName("患者甲");
        when(userMapper.selectById(4L)).thenReturn(pUser);
        DiscomfortRecord d = new DiscomfortRecord();
        d.setId(61L);
        d.setExerciseRecordId(55L);
        d.setOccurTime(LocalDateTime.now().minusHours(1));
        d.setPainScore(4);
        d.setDescription("不适描述");
        when(discomfortRecordMapper.selectList(any())).thenReturn(List.of(d));
        when(riskService.patientRiskHistory(eq(5L), any(), any(), any())).thenReturn(new LinkedHashMap<>());

        Map<String, Object> listItem = therapistService.requests(3L, null).get(0);
        assertFalse(listItem.containsKey("summaryId"));
        assertFalse(listItem.containsKey("riskAlertId"));
        assertNull(listItem.get("riskLevel"));
        assertNull(listItem.get("riskMessage"));

        Map<String, Object> result = therapistService.patientData(3L, 31L);
        Map<String, Object> data = (Map<String, Object>) result.get("data");
        List<Map<String, Object>> discomforts = (List<Map<String, Object>>) data.get("discomforts");
        assertEquals(1, discomforts.size());
        assertFalse(discomforts.get(0).containsKey("exerciseRecordId"));
        assertFalse(discomforts.get(0).containsKey("linkedExerciseType"));
        Map<String, Object> requestPart = (Map<String, Object>) result.get("request");
        assertFalse(requestPart.containsKey("summaryId"));
        assertFalse(requestPart.containsKey("riskAlertId"));
        verify(exerciseRecordMapper, never()).selectList(any());
        ArgumentCaptor<Collection<String>> typesCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(riskService).patientRiskHistory(eq(5L), typesCaptor.capture(), any(), any());
        assertEquals(Set.of(RiskService.SOURCE_DISCOMFORT), new HashSet<>(typesCaptor.getValue()));
    }

    @Test
    @SuppressWarnings("unchecked")
    void revokedDiscomfortAndAiSummaryHideAllRelatedPatientData() {
        HelpRequest req = request("serving");
        req.setCreatedAt(LocalDateTime.now().minusDays(1));
        req.setSummaryId(88L);
        when(helpRequestMapper.selectById(31L)).thenReturn(req);
        when(authorizationMapper.selectList(any())).thenReturn(List.of(
                auth("basic"), revokedAuth("discomfort"), revokedAuth("ai_summary")));
        when(guidanceMapper.selectOne(any())).thenReturn(null);
        User pUser = new User();
        pUser.setRealName("患者甲");
        when(userMapper.selectById(4L)).thenReturn(pUser);

        Map<String, Object> result = therapistService.patientData(3L, 31L);

        Map<String, Object> data = (Map<String, Object>) result.get("data");
        assertFalse(data.containsKey("discomforts"));
        assertFalse(data.containsKey("exercises"));
        assertFalse(data.containsKey("riskHistory"));
        assertEquals(Boolean.FALSE, data.get("aiSummaryAuthorized"));
        assertNull(data.get("stageSummaries"));
        Map<String, Object> requestPart = (Map<String, Object>) result.get("request");
        assertFalse(requestPart.containsKey("summaryId"));
        verify(discomfortRecordMapper, never()).selectList(any());
        verify(exerciseRecordMapper, never()).selectList(any());
        verify(riskService, never()).patientRiskHistory(any(), any(), any(), any());
        verify(patientService, never()).summariesForPatient(any());
    }
}
