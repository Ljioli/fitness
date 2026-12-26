package com.fitness.modules.admin.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.common.BusinessException;
import com.fitness.entity.Dict;
import com.fitness.entity.Notice;
import com.fitness.entity.OperationLog;
import com.fitness.entity.Patient;
import com.fitness.entity.Therapist;
import com.fitness.entity.User;
import com.fitness.mapper.AuthorizationMapper;
import com.fitness.mapper.DictMapper;
import com.fitness.mapper.HelpRequestMapper;
import com.fitness.mapper.KnowledgeChunkMapper;
import com.fitness.mapper.KnowledgeDocMapper;
import com.fitness.mapper.NoticeMapper;
import com.fitness.mapper.OperationLogMapper;
import com.fitness.mapper.PatientMapper;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 康复师审核规则：驳回原因必填、审核记录审核人与审核时间、操作日志不记录密码。
 */
@ExtendWith(MockitoExtension.class)
class AdminTherapistAuditRuleTest {

    @Mock private UserMapper userMapper;
    @Mock private PatientMapper patientMapper;
    @Mock private TherapistMapper therapistMapper;
    @Mock private HelpRequestMapper helpRequestMapper;
    @Mock private AuthorizationMapper authorizationMapper;
    @Mock private KnowledgeDocMapper knowledgeDocMapper;
    @Mock private KnowledgeChunkMapper knowledgeChunkMapper;
    @Mock private DictMapper dictMapper;
    @Mock private OperationLogMapper operationLogMapper;
    @Mock private NoticeMapper noticeMapper;

    @InjectMocks private AdminService service;

    @BeforeAll
    static void initLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        for (Class<?> entity : List.of(User.class, Patient.class, Therapist.class, Dict.class,
                Notice.class, OperationLog.class)) {
            TableInfoHelper.initTableInfo(assistant, entity);
        }
    }

    @BeforeEach
    void setUp() {
        lenient().when(operationLogMapper.insert(any(OperationLog.class))).thenReturn(1);
        lenient().when(therapistMapper.update(any(), any())).thenReturn(1);
    }

    private static Therapist therapist(Long id, Long userId, String auditStatus) {
        Therapist t = new Therapist();
        t.setId(id);
        t.setUserId(userId);
        t.setAuditStatus(auditStatus);
        t.setSpecialty("运动损伤康复");
        t.setSource("self_register");
        t.setCreatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        return t;
    }

    private static User user(Long id, String username, String realName, String role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setRealName(realName);
        u.setRole(role);
        u.setEnabled(1);
        return u;
    }

    @Test
    void rejectAuditRequiresNonBlankRemark() {
        Therapist pending = therapist(21L, 31L, "pending");
        when(therapistMapper.selectById(21L)).thenReturn(pending);

        for (String blank : new String[]{null, "", "   "}) {
            BusinessException e = assertThrows(BusinessException.class,
                    () -> service.rejectAudit(1L, 21L, blank));
            assertEquals(400, e.getCode());
            assertTrue(e.getMessage().contains("请填写驳回原因"));
        }
        verify(therapistMapper, never()).update(any(), any());
        verify(operationLogMapper, never()).insert(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectAuditWithRemarkRecordsAuditorAndTimeAndLogs() {
        Therapist pending = therapist(21L, 31L, "pending");
        Therapist rejected = therapist(21L, 31L, "rejected");
        rejected.setAuditRemark("证件照片模糊，请重新上传");
        rejected.setAuditorId(1L);
        User u = user(31L, "new_therapist", "新康复师", "therapist");
        when(therapistMapper.selectById(21L)).thenReturn(pending, rejected);
        when(userMapper.selectById(31L)).thenReturn(u);

        service.rejectAudit(1L, 21L, "  证件照片模糊，请重新上传  ");

        ArgumentCaptor<LambdaUpdateWrapper<Therapist>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(therapistMapper).update(isNull(), captor.capture());
        String sqlSet = captor.getValue().getSqlSet();
        assertTrue(sqlSet.contains("audit_status"));
        assertTrue(sqlSet.contains("auditor_id"));
        assertTrue(sqlSet.contains("audited_at"));
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("rejected"));
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("证件照片模糊，请重新上传"));
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue(1L));

        ArgumentCaptor<OperationLog> logCaptor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogMapper).insert(logCaptor.capture());
        assertEquals("驳回康复师注册", logCaptor.getValue().getOperation());
        assertTrue(logCaptor.getValue().getDetail().contains("new_therapist"));
        assertTrue(logCaptor.getValue().getDetail().contains("证件照片模糊，请重新上传"));
        assertFalse(logCaptor.getValue().getDetail().contains("密码"));
        assertFalse(logCaptor.getValue().getDetail().contains("123456"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void approveAuditRecordsAuditorAndTime() {
        Therapist pending = therapist(21L, 31L, "pending");
        Therapist approved = therapist(21L, 31L, "approved");
        approved.setAuditRemark("资料齐全");
        approved.setAuditorId(1L);
        User u = user(31L, "new_therapist", "新康复师", "therapist");
        when(therapistMapper.selectById(21L)).thenReturn(pending, approved);
        when(userMapper.selectById(31L)).thenReturn(u);

        service.approveAudit(1L, 21L, "资料齐全");

        ArgumentCaptor<LambdaUpdateWrapper<Therapist>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(therapistMapper).update(isNull(), captor.capture());
        String sqlSet = captor.getValue().getSqlSet();
        assertTrue(sqlSet.contains("auditor_id"));
        assertTrue(sqlSet.contains("audited_at"));
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("approved"));
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue(1L));

        ArgumentCaptor<OperationLog> logCaptor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogMapper).insert(logCaptor.capture());
        assertEquals("审核通过康复师注册", logCaptor.getValue().getOperation());
        assertTrue(logCaptor.getValue().getDetail().contains("资料齐全"));
    }
}
