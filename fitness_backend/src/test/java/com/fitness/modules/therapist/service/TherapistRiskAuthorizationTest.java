package com.fitness.modules.therapist.service;

import com.fitness.common.BusinessException;
import com.fitness.entity.Authorization;
import com.fitness.entity.HelpRequest;
import com.fitness.entity.Patient;
import com.fitness.entity.Therapist;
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
import com.fitness.modules.patient.service.RiskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模块4 康复师查看患者风险历史的授权测试：
 * 只有存在已受理/服务中/已完成的服务关系，且申请授权了运动或不适记录时才可查看；
 * 待处理、已拒绝或与该患者无服务关系的康复师一律拒绝。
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

    @InjectMocks private TherapistService therapistService;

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

    private void forbidden() {
        BusinessException e = assertThrows(BusinessException.class,
                () -> therapistService.patientRiskHistory(3L, 5L));
        assertEquals(403, e.getCode());
        verify(riskService, never()).patientRiskHistory(any(), any());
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
    void servingRequestUsesOnlyAuthorizedSourceTypes() {
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(request("serving")));
        when(authorizationMapper.selectList(any())).thenReturn(List.of(auth("basic"), auth("discomfort")));
        when(riskService.patientRiskHistory(eq(5L), any())).thenReturn(new LinkedHashMap<>());

        therapistService.patientRiskHistory(3L, 5L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<String>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(riskService).patientRiskHistory(eq(5L), captor.capture());
        assertEquals(Set.of(RiskService.SOURCE_DISCOMFORT), new HashSet<>(captor.getValue()));
    }

    @Test
    void completedRequestStillAllowsAuthorizedRiskHistory() {
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(request("completed")));
        when(authorizationMapper.selectList(any())).thenReturn(List.of(auth("exercise")));
        Map<String, Object> history = new LinkedHashMap<>();
        history.put("alerts", List.of());
        when(riskService.patientRiskHistory(eq(5L), any())).thenReturn(history);

        assertEquals(history, therapistService.patientRiskHistory(3L, 5L));
    }
}