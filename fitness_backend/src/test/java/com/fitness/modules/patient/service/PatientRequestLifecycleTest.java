package com.fitness.modules.patient.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.common.BusinessException;
import com.fitness.entity.Authorization;
import com.fitness.entity.ChatMessage;
import com.fitness.entity.ChatSession;
import com.fitness.entity.HelpRequest;
import com.fitness.entity.Patient;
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
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模块6专项：患者端撤回原子条件更新、撤回保留申请与授权审计、授权撤销保留记录不物理删除。
 */
@ExtendWith(MockitoExtension.class)
class PatientRequestLifecycleTest {

    @Mock private UserMapper userMapper;
    @Mock private PatientMapper patientMapper;
    @Mock private TherapistMapper therapistMapper;
    @Mock private HelpRequestMapper helpRequestMapper;
    @Mock private AuthorizationMapper authorizationMapper;
    @Mock private ExerciseRecordMapper exerciseRecordMapper;
    @Mock private DiscomfortRecordMapper discomfortRecordMapper;
    @Mock private GuidanceMapper guidanceMapper;
    @Mock private StageSummaryMapper stageSummaryMapper;
    @Mock private KnowledgeDocMapper knowledgeDocMapper;
    @Mock private DictMapper dictMapper;
    @Mock private RehabProfileSupport rehabProfileSupport;
    @Mock private RehabRecordSupport rehabRecordSupport;
    @Mock private RiskService riskService;

    @InjectMocks private PatientService patientService;

    private Patient patient;

    @BeforeAll
    static void initLambdaCache() {
        for (Class<?> entity : List.of(HelpRequest.class, Authorization.class, ChatSession.class, ChatMessage.class)) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), entity.getSimpleName()), entity);
        }
    }

    @BeforeEach
    void setUp() {
        patient = new Patient();
        patient.setId(5L);
        patient.setUserId(2L);
        lenient().when(patientMapper.selectOne(any())).thenReturn(patient);
        lenient().when(patientMapper.selectById(5L)).thenReturn(patient);
    }

    private HelpRequest request(String status) {
        HelpRequest r = new HelpRequest();
        r.setId(31L);
        r.setPatientId(5L);
        r.setTherapistId(9L);
        r.setDescription("膝盖训练后疼痛");
        r.setStatus(status);
        r.setCreatedAt(LocalDateTime.now().minusHours(2));
        return r;
    }

    private Authorization auth(Long id, String type) {
        Authorization a = new Authorization();
        a.setId(id);
        a.setRequestId(31L);
        a.setAuthType(type);
        return a;
    }

    @Test
    @SuppressWarnings("unchecked")
    void withdrawPendingRequestMarksWithdrawnAndKeepsRequestAndAuthorizations() {
        HelpRequest req = request("pending");
        when(helpRequestMapper.selectById(31L)).thenReturn(req);
        when(helpRequestMapper.update(isNull(), any())).thenReturn(1);
        when(authorizationMapper.selectList(any())).thenReturn(
                List.of(auth(1L, "basic"), auth(2L, "exercise"), auth(3L, "ai_summary")));
        when(guidanceMapper.selectOne(any())).thenReturn(null);

        Map<String, Object> result = patientService.withdrawRequest(2L, 31L);

        assertEquals("withdrawn", result.get("status"));
        assertNotNull(result.get("withdrawnAt"));
        ArgumentCaptor<LambdaUpdateWrapper<HelpRequest>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(helpRequestMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getSqlSegment().contains("status"));
        assertTrue(captor.getValue().getParamNameValuePairs().values().contains("pending"));
        assertTrue(captor.getValue().getParamNameValuePairs().values().contains("withdrawn"));
        verify(riskService).revertHelpRequest(31L);
        // 撤回不物理删除申请与授权记录，授权行原样保留用于审计
        verify(helpRequestMapper, never()).delete(any());
        verify(authorizationMapper, never()).delete(any());
        verify(authorizationMapper, never()).update(isNull(), any());
    }

    @Test
    void withdrawReturnsStateChangedWhenAtomicUpdateAffectsZeroRows() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("pending"));
        when(helpRequestMapper.update(isNull(), any())).thenReturn(0);

        BusinessException e = assertThrows(BusinessException.class,
                () -> patientService.withdrawRequest(2L, 31L));

        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("状态已变化"));
        verify(riskService, never()).revertHelpRequest(any());
        verify(helpRequestMapper, never()).delete(any());
        verify(authorizationMapper, never()).delete(any());
    }

    @Test
    void withdrawRejectsNonPendingRequest() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("serving"));

        BusinessException e = assertThrows(BusinessException.class,
                () -> patientService.withdrawRequest(2L, 31L));

        assertEquals(409, e.getCode());
        verify(helpRequestMapper, never()).update(isNull(), any());
        verify(riskService, never()).revertHelpRequest(any());
        verify(authorizationMapper, never()).delete(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void updateAuthorizationsRevokeWritesRevokedAtInsteadOfDeletingRows() {
        when(helpRequestMapper.selectById(31L)).thenReturn(request("serving"));
        when(authorizationMapper.selectList(any())).thenReturn(List.of(
                auth(1L, "basic"), auth(2L, "exercise"), auth(3L, "discomfort"), auth(4L, "ai_summary")));

        Map<String, Object> result = patientService.updateAuthorizations(2L, 31L, List.of("basic", "exercise"));

        assertEquals(List.of("basic", "exercise"), result.get("authTypes"));
        ArgumentCaptor<LambdaUpdateWrapper<Authorization>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(authorizationMapper, times(2)).update(isNull(), captor.capture());
        for (LambdaUpdateWrapper<Authorization> wrapper : captor.getAllValues()) {
            assertTrue(wrapper.getSqlSet().contains("revoked_at"));
            assertTrue(wrapper.getParamNameValuePairs().values().stream().anyMatch(v -> v instanceof LocalDateTime));
        }
        verify(authorizationMapper, never()).delete(any());
    }
}
