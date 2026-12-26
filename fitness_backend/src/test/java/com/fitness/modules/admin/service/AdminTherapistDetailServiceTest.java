package com.fitness.modules.admin.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.common.BusinessException;
import com.fitness.common.FileStorage;
import com.fitness.entity.Dict;
import com.fitness.entity.OperationLog;
import com.fitness.entity.Patient;
import com.fitness.entity.Therapist;
import com.fitness.entity.TherapistCredential;
import com.fitness.entity.User;
import com.fitness.mapper.DictMapper;
import com.fitness.mapper.OperationLogMapper;
import com.fitness.mapper.TherapistCredentialMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.modules.admin.dto.TherapistCredentialUpdateRequest;
import com.fitness.modules.admin.dto.UpdateTherapistRequest;
import com.fitness.modules.therapist.service.TherapistCredentialService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 管理员康复师详情抽屉：详情字段、无证件空列表、编辑保存与校验、操作日志。
 */
@ExtendWith(MockitoExtension.class)
class AdminTherapistDetailServiceTest {

    private UserMapper userMapper;
    private TherapistMapper therapistMapper;
    private TherapistCredentialMapper credentialMapper;
    private DictMapper dictMapper;
    private OperationLogMapper operationLogMapper;
    private TherapistCredentialService credentialService;
    private AdminTherapistDetailService service;

    @TempDir
    Path tempDir;

    @BeforeAll
    static void initLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        for (Class<?> entity : List.of(User.class, Patient.class, Therapist.class, TherapistCredential.class,
                Dict.class, OperationLog.class)) {
            TableInfoHelper.initTableInfo(assistant, entity);
        }
    }

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        therapistMapper = mock(TherapistMapper.class);
        credentialMapper = mock(TherapistCredentialMapper.class);
        dictMapper = mock(DictMapper.class);
        operationLogMapper = mock(OperationLogMapper.class);
        credentialService = new TherapistCredentialService(credentialMapper, therapistMapper,
                new FileStorage(tempDir.toString()));
        service = new AdminTherapistDetailService(userMapper, therapistMapper, credentialMapper, dictMapper,
                operationLogMapper, credentialService);

        lenient().when(dictMapper.selectCount(any())).thenReturn(1L);
        lenient().when(operationLogMapper.insert(any(OperationLog.class))).thenReturn(1);
        lenient().when(userMapper.update(any(), any())).thenReturn(1);
        lenient().when(therapistMapper.update(any(), any())).thenReturn(1);
        lenient().when(credentialMapper.update(any(), any())).thenReturn(1);
    }

    private static User user(Long id, String username, String realName, String role, Integer enabled) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setRealName(realName);
        u.setRole(role);
        u.setEnabled(enabled);
        u.setFirstLogin(0);
        return u;
    }

    private static Therapist therapist(Long id, Long userId, String auditStatus) {
        Therapist t = new Therapist();
        t.setId(id);
        t.setUserId(userId);
        t.setAuditStatus(auditStatus);
        t.setSpecialty("运动损伤康复");
        t.setTitle("康复治疗师");
        t.setInstitution("市康复医院");
        t.setYearsOfExperience(5);
        t.setIntroduction("简介");
        t.setSource("self_register");
        t.setCreatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        return t;
    }

    private static TherapistCredential credential(Long id, Long therapistId) {
        TherapistCredential c = new TherapistCredential();
        c.setId(id);
        c.setTherapistId(therapistId);
        c.setCredentialType("康复治疗师资格证");
        c.setCredentialNo("RT-001");
        c.setIssuer("省卫健委");
        c.setValidUntil(LocalDate.of(2030, 12, 31));
        c.setStoredName("0123456789abcdef0123456789abcdef.png");
        c.setOriginalName("cert.png");
        c.setFileSize(1024L);
        c.setContentType("image/png");
        return c;
    }

    private static UpdateTherapistRequest validUpdate() {
        UpdateTherapistRequest req = new UpdateTherapistRequest();
        req.setRealName("李康复");
        req.setPhone("13900000000");
        req.setInstitution("新康复机构");
        req.setTitle("主管康复治疗师");
        req.setSpecialty("运动损伤康复");
        req.setYearsOfExperience(9);
        req.setIntroduction("更新后的个人简介");
        TherapistCredentialUpdateRequest c = new TherapistCredentialUpdateRequest();
        c.setId(11L);
        c.setCredentialType("康复治疗师资格证");
        c.setCredentialNo("RT-2026-999");
        c.setIssuer("国家卫生健康委员会");
        c.setValidUntil("2031-01-01");
        req.setCredentials(new ArrayList<>(List.of(c)));
        return req;
    }

    @Test
    @SuppressWarnings("unchecked")
    void detailReturnsProfileCredentialsAndAuditInfo() {
        Therapist t = therapist(1L, 3L, "approved");
        t.setInstitution("市康复医院");
        t.setYearsOfExperience(8);
        t.setAuditorId(1L);
        t.setAuditedAt(LocalDateTime.of(2026, 12, 20, 9, 30));
        t.setAuditRemark("资料齐全");
        User u = user(3L, "therapist01", "李康复", "therapist", 1);
        u.setAvatarUrl("/api/auth/avatar/abc.png");
        User admin = user(1L, "admin", "管理员", "admin", 1);
        when(therapistMapper.selectById(1L)).thenReturn(t);
        when(userMapper.selectById(3L)).thenReturn(u);
        when(userMapper.selectById(1L)).thenReturn(admin);
        when(credentialMapper.selectList(any())).thenReturn(List.of(credential(11L, 1L)));

        Map<String, Object> detail = service.detail(1L);

        assertEquals(1L, detail.get("therapistId"));
        assertEquals("therapist01", detail.get("username"));
        assertEquals("李康复", detail.get("realName"));
        assertEquals("/api/auth/avatar/abc.png", detail.get("avatarUrl"));
        assertEquals("市康复医院", detail.get("institution"));
        assertEquals(8, detail.get("yearsOfExperience"));
        assertEquals("approved", detail.get("statusKey"));
        assertEquals("已通过", detail.get("statusKeyText"));
        assertEquals("管理员", detail.get("auditorName"));
        assertEquals(LocalDateTime.of(2026, 12, 20, 9, 30), detail.get("auditedAt"));
        assertEquals("资料齐全", detail.get("auditRemark"));

        List<Map<String, Object>> creds = (List<Map<String, Object>>) detail.get("credentials");
        assertEquals(1, creds.size());
        assertEquals("康复治疗师资格证", creds.get(0).get("credentialType"));
        assertEquals("RT-001", creds.get(0).get("credentialNo"));
        assertEquals("省卫健委", creds.get(0).get("issuer"));
        assertEquals(LocalDate.of(2030, 12, 31), creds.get(0).get("validUntil"));
        assertEquals(true, creds.get(0).get("hasFile"));
        assertFalse(creds.get(0).containsKey("storedName"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void detailForTherapistWithoutCredentialsReturnsEmptyList() {
        Therapist t = therapist(2L, 4L, "approved");
        t.setAuditorId(null);
        t.setAuditedAt(null);
        t.setAuditRemark(null);
        User u = user(4L, "therapist02", "王治疗", "therapist", 1);
        when(therapistMapper.selectById(2L)).thenReturn(t);
        when(userMapper.selectById(4L)).thenReturn(u);
        when(credentialMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> detail = service.detail(2L);

        assertNotNull(detail.get("credentials"));
        assertTrue(((List<?>) detail.get("credentials")).isEmpty());
        assertNull(detail.get("auditorName"));
        assertNull(detail.get("auditedAt"));
        assertNull(detail.get("auditRemark"));
    }

    @Test
    void detailMissingTherapistReturnsNotFound() {
        when(therapistMapper.selectById(99L)).thenReturn(null);
        BusinessException e = assertThrows(BusinessException.class, () -> service.detail(99L));
        assertEquals(404, e.getCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void updateSavesProfileAndCredentialTextAndWritesLog() {
        Therapist t = therapist(1L, 3L, "approved");
        User u = user(3L, "therapist01", "李康复", "therapist", 1);
        TherapistCredential c = credential(11L, 1L);
        when(therapistMapper.selectById(1L)).thenReturn(t);
        when(userMapper.selectById(3L)).thenReturn(u);
        when(credentialMapper.selectById(11L)).thenReturn(c);
        when(credentialMapper.selectList(any())).thenReturn(List.of(c));

        Map<String, Object> result = service.update(1L, 1L, validUpdate());

        ArgumentCaptor<LambdaUpdateWrapper<User>> userCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(userMapper).update(isNull(), userCaptor.capture());
        assertTrue(userCaptor.getValue().getParamNameValuePairs().containsValue("李康复"));
        assertTrue(userCaptor.getValue().getParamNameValuePairs().containsValue("13900000000"));

        ArgumentCaptor<LambdaUpdateWrapper<Therapist>> tCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(therapistMapper).update(isNull(), tCaptor.capture());
        String sqlSet = tCaptor.getValue().getSqlSet();
        assertTrue(sqlSet.contains("institution"));
        assertTrue(sqlSet.contains("years_of_experience"));
        assertTrue(sqlSet.contains("specialty"));
        assertTrue(tCaptor.getValue().getParamNameValuePairs().containsValue("新康复机构"));
        assertTrue(tCaptor.getValue().getParamNameValuePairs().containsValue(9));
        assertTrue(tCaptor.getValue().getParamNameValuePairs().containsValue("更新后的个人简介"));

        ArgumentCaptor<LambdaUpdateWrapper<TherapistCredential>> cCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(credentialMapper).update(isNull(), cCaptor.capture());
        assertTrue(cCaptor.getValue().getParamNameValuePairs().containsValue("RT-2026-999"));
        assertTrue(cCaptor.getValue().getParamNameValuePairs().containsValue("国家卫生健康委员会"));
        assertTrue(cCaptor.getValue().getParamNameValuePairs().containsValue(LocalDate.of(2031, 1, 1)));

        ArgumentCaptor<OperationLog> logCaptor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogMapper).insert(logCaptor.capture());
        assertEquals("编辑康复师资料", logCaptor.getValue().getOperation());
        assertTrue(logCaptor.getValue().getDetail().contains("therapist01"));
        assertTrue(logCaptor.getValue().getDetail().contains("证件文字信息 1 份"));
        assertFalse(logCaptor.getValue().getDetail().contains("密码"));
        assertFalse(logCaptor.getValue().getDetail().contains("password"));
        assertFalse(logCaptor.getValue().getDetail().contains("123456"));
        assertNotNull(result.get("credentials"));
    }

    @Test
    void updateWithoutCredentialsStillSavesProfile() {
        Therapist t = therapist(1L, 3L, "approved");
        User u = user(3L, "therapist01", "李康复", "therapist", 1);
        when(therapistMapper.selectById(1L)).thenReturn(t);
        when(userMapper.selectById(3L)).thenReturn(u);
        when(credentialMapper.selectList(any())).thenReturn(List.of());
        UpdateTherapistRequest req = validUpdate();
        req.setCredentials(null);

        service.update(1L, 1L, req);

        verify(credentialMapper, never()).update(any(), any());
        ArgumentCaptor<OperationLog> logCaptor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogMapper).insert(logCaptor.capture());
        assertEquals("编辑康复师资料", logCaptor.getValue().getOperation());
        assertFalse(logCaptor.getValue().getDetail().contains("证件文字信息"));
    }

    private void stubExisting() {
        Therapist t = therapist(1L, 3L, "approved");
        User u = user(3L, "therapist01", "李康复", "therapist", 1);
        when(therapistMapper.selectById(1L)).thenReturn(t);
        when(userMapper.selectById(3L)).thenReturn(u);
        lenient().when(credentialMapper.selectById(11L)).thenReturn(credential(11L, 1L));
    }

    private void assertRejectedWithoutWrites(UpdateTherapistRequest req, String messagePart) {
        BusinessException e = assertThrows(BusinessException.class, () -> service.update(1L, 1L, req));
        assertEquals(400, e.getCode());
        assertTrue(e.getMessage().contains(messagePart), "实际提示：" + e.getMessage());
        verify(userMapper, never()).update(any(), any());
        verify(therapistMapper, never()).update(any(), any());
        verify(credentialMapper, never()).update(any(), any());
        verify(operationLogMapper, never()).insert(any());
    }

    @Test
    void updateRejectsBlankRealName() {
        stubExisting();
        UpdateTherapistRequest req = validUpdate();
        req.setRealName("  ");
        assertRejectedWithoutWrites(req, "姓名不能为空");
    }

    @Test
    void updateRejectsInvalidSpecialty() {
        stubExisting();
        when(dictMapper.selectCount(any())).thenReturn(0L);
        UpdateTherapistRequest req = validUpdate();
        req.setSpecialty("不存在的方向");
        assertRejectedWithoutWrites(req, "不支持的专业方向");
    }

    @Test
    void updateRejectsInvalidYears() {
        stubExisting();
        UpdateTherapistRequest req = validUpdate();
        req.setYearsOfExperience(81);
        assertRejectedWithoutWrites(req, "从业年限");
    }

    @Test
    void updateRejectsBlankCredentialNo() {
        stubExisting();
        UpdateTherapistRequest req = validUpdate();
        req.getCredentials().get(0).setCredentialNo(" ");
        assertRejectedWithoutWrites(req, "证件编号不能为空");
    }

    @Test
    void updateRejectsInvalidValidUntil() {
        stubExisting();
        UpdateTherapistRequest req = validUpdate();
        req.getCredentials().get(0).setValidUntil("2026/01/01");
        assertRejectedWithoutWrites(req, "有效期格式");
    }

    @Test
    void updateRejectsCredentialNotOwnedByTherapist() {
        Therapist t = therapist(1L, 3L, "approved");
        User u = user(3L, "therapist01", "李康复", "therapist", 1);
        when(therapistMapper.selectById(1L)).thenReturn(t);
        when(userMapper.selectById(3L)).thenReturn(u);
        when(credentialMapper.selectById(11L)).thenReturn(credential(11L, 99L));
        UpdateTherapistRequest req = validUpdate();
        assertRejectedWithoutWrites(req, "不属于该康复师");
    }

    @Test
    void updateRejectsDuplicateCredentialIds() {
        stubExisting();
        UpdateTherapistRequest req = validUpdate();
        TherapistCredentialUpdateRequest dup = new TherapistCredentialUpdateRequest();
        dup.setId(11L);
        dup.setCredentialType("资格证");
        dup.setCredentialNo("NO-2");
        dup.setIssuer("机构");
        req.getCredentials().add(dup);
        assertRejectedWithoutWrites(req, "重复");
    }
}
