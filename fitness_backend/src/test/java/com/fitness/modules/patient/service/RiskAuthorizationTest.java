package com.fitness.modules.patient.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.entity.HelpRequest;
import com.fitness.entity.Patient;
import com.fitness.entity.RiskAlert;
import com.fitness.entity.Therapist;
import com.fitness.entity.User;
import com.fitness.mapper.HelpRequestMapper;
import com.fitness.mapper.PatientMapper;
import com.fitness.mapper.RiskAlertMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模块4 授权隔离测试（Mockito，不依赖数据库）。
 * 验证康复师风险查询只落在本人求助申请关联的预警上，患者风险历史只按已授权来源类型过滤。
 */
class RiskAuthorizationTest {

    private RiskAlertMapper riskAlertMapper;
    private HelpRequestMapper helpRequestMapper;
    private PatientMapper patientMapper;
    private TherapistMapper therapistMapper;
    private UserMapper userMapper;
    private RiskService service;

    @BeforeAll
    static void initLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, RiskAlert.class);
        TableInfoHelper.initTableInfo(assistant, HelpRequest.class);
        TableInfoHelper.initTableInfo(assistant, Therapist.class);
    }

    @BeforeEach
    void setUp() {
        riskAlertMapper = mock(RiskAlertMapper.class);
        helpRequestMapper = mock(HelpRequestMapper.class);
        patientMapper = mock(PatientMapper.class);
        therapistMapper = mock(TherapistMapper.class);
        userMapper = mock(UserMapper.class);
        service = new RiskService(riskAlertMapper, patientMapper, therapistMapper, userMapper,
                helpRequestMapper, null, null, null);
    }

    private void approvedTherapist() {
        Therapist t = new Therapist();
        t.setId(9L);
        t.setUserId(3L);
        t.setAuditStatus("approved");
        when(therapistMapper.selectOne(any())).thenReturn(t);
    }

    private static HelpRequest request(Long id, String status) {
        HelpRequest r = new HelpRequest();
        r.setId(id);
        r.setStatus(status);
        return r;
    }

    /** 收集 Wrapper 参数值（MP 会把 in 集合展开成多个 MPGENVAL 占位参数） */
    private static List<Object> params(AbstractWrapper<?, ?, ?> wrapper) {
        List<Object> flat = new ArrayList<>();
        for (Object v : wrapper.getParamNameValuePairs().values()) {
            if (v instanceof Collection<?> c) {
                flat.addAll(c);
            } else {
                flat.add(v);
            }
        }
        return flat;
    }

    @Test
    void therapistAlertsOnlyQueriesOwnHelpRequests() {
        approvedTherapist();
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(request(11L, "pending"), request(12L, "serving")));
        when(riskAlertMapper.selectList(any())).thenReturn(new ArrayList<>());

        service.therapistAlerts(3L, "open");

        ArgumentCaptor<AbstractWrapper> captor = ArgumentCaptor.forClass(AbstractWrapper.class);
        verify(riskAlertMapper).selectList(captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = captor.getValue();
        assertTrue(wrapper.getSqlSegment().contains("help_request_id"));
        List<Object> params = params(wrapper);
        assertTrue(params.contains(11L));
        assertTrue(params.contains(12L));
    }

    @Test
    void therapistAlertsReturnsEmptyWithoutOwnRequests() {
        approvedTherapist();
        when(helpRequestMapper.selectList(any())).thenReturn(new ArrayList<>());

        List<Map<String, Object>> result = service.therapistAlerts(3L, null);

        assertTrue(result.isEmpty());
        verify(riskAlertMapper, never()).selectList(any());
    }

    @Test
    void therapistRiskPatientsOnlyQueriesOwnHelpRequests() {
        approvedTherapist();
        when(helpRequestMapper.selectList(any())).thenReturn(List.of(request(21L, "serving")));
        when(riskAlertMapper.selectList(any())).thenReturn(new ArrayList<>());

        service.therapistRiskPatients(3L);

        ArgumentCaptor<AbstractWrapper> captor = ArgumentCaptor.forClass(AbstractWrapper.class);
        verify(riskAlertMapper).selectList(captor.capture());
        assertTrue(captor.getValue().getSqlSegment().contains("help_request_id"));
        assertTrue(params(captor.getValue()).contains(21L));
    }

    @Test
    void patientRiskHistoryFiltersByAuthorizedSourceTypes() {
        Patient patient = new Patient();
        patient.setId(5L);
        patient.setUserId(4L);
        when(patientMapper.selectById(5L)).thenReturn(patient);
        User user = new User();
        user.setRealName("张三");
        when(userMapper.selectById(4L)).thenReturn(user);
        when(riskAlertMapper.selectList(any())).thenReturn(new ArrayList<>());

        service.patientRiskHistory(5L, Set.of(RiskService.SOURCE_DISCOMFORT));

        ArgumentCaptor<AbstractWrapper> captor = ArgumentCaptor.forClass(AbstractWrapper.class);
        verify(riskAlertMapper).selectList(captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = captor.getValue();
        assertTrue(wrapper.getSqlSegment().contains("source_type"));
        List<Object> params = params(wrapper);
        assertTrue(params.contains(RiskService.SOURCE_DISCOMFORT));
        assertTrue(!params.contains(RiskService.SOURCE_EXERCISE));
    }

    @Test
    void patientRiskHistoryWithoutSourceTypesDoesNotQuery() {
        Map<String, Object> result = service.patientRiskHistory(5L, Set.of());
        assertEquals(0, result.get("total"));
        verify(riskAlertMapper, never()).selectList(any());
    }
}