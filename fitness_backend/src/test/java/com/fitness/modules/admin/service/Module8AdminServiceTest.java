package com.fitness.modules.admin.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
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
import com.fitness.modules.admin.dto.DictRequest;
import com.fitness.modules.admin.dto.DictUpdateRequest;
import com.fitness.modules.admin.dto.NoticeRequest;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模块8 管理员端单元测试：康复师账号/注册审核合并页签、用户管理去重、
 * 敏感操作日志可追溯、字典管理、公告管理、操作日志筛选。
 */
@ExtendWith(MockitoExtension.class)
class Module8AdminServiceTest {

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
        lenient().when(userMapper.update(any(), any())).thenReturn(1);
        lenient().when(dictMapper.insert(any(Dict.class))).thenReturn(1);
        lenient().when(noticeMapper.insert(any(Notice.class))).thenReturn(1);
        lenient().when(therapistMapper.update(any(), any())).thenReturn(1);
    }

    private static User user(Long id, String username, String realName, String role, Integer enabled) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setRealName(realName);
        u.setRole(role);
        u.setEnabled(enabled);
        u.setFirstLogin(0);
        u.setCreatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        return u;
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

    @Test
    @SuppressWarnings("unchecked")
    void therapistTabsAreMutuallyExclusiveAndSummaryMatches() {
        User u1 = user(11L, "t_pending", "待审康复师", "therapist", 1);
        User u2 = user(12L, "t_approved", "通过康复师", "therapist", 1);
        User u3 = user(13L, "t_rejected", "驳回康复师", "therapist", 1);
        User u4 = user(14L, "t_dis_ok", "已停用通过", "therapist", 0);
        User u5 = user(15L, "t_dis_pending", "已停用待审", "therapist", 0);
        List<Therapist> therapists = List.of(
                therapist(1L, 11L, "pending"),
                therapist(2L, 12L, "approved"),
                therapist(3L, 13L, "rejected"),
                therapist(4L, 14L, "approved"),
                therapist(5L, 15L, "pending")
        );
        when(therapistMapper.selectList(any())).thenReturn(therapists);
        when(userMapper.selectById(11L)).thenReturn(u1);
        when(userMapper.selectById(12L)).thenReturn(u2);
        when(userMapper.selectById(13L)).thenReturn(u3);
        when(userMapper.selectById(14L)).thenReturn(u4);
        when(userMapper.selectById(15L)).thenReturn(u5);

        List<Map<String, Object>> pending = service.therapists("pending", null);
        assertEquals(1, pending.size());
        assertEquals("t_pending", pending.get(0).get("username"));
        assertEquals("pending", pending.get(0).get("statusKey"));

        List<Map<String, Object>> approved = service.therapists("approved", null);
        assertEquals(1, approved.size());
        assertEquals("t_approved", approved.get(0).get("username"));

        List<Map<String, Object>> rejected = service.therapists("rejected", null);
        assertEquals(1, rejected.size());
        assertEquals("t_rejected", rejected.get(0).get("username"));

        List<Map<String, Object>> disabled = service.therapists("disabled", null);
        assertEquals(2, disabled.size());
        assertTrue(disabled.stream().allMatch(m -> "disabled".equals(m.get("statusKey"))));

        List<Map<String, Object>> all = service.therapists("all", "通过");
        assertEquals(2, all.size());
        assertTrue(all.stream().allMatch(m -> String.valueOf(m.get("realName")).contains("通过")));

        Map<String, Object> summary = service.therapistSummary();
        assertEquals(1L, summary.get("pending"));
        assertEquals(1L, summary.get("approved"));
        assertEquals(1L, summary.get("rejected"));
        assertEquals(2L, summary.get("disabled"));
        assertEquals(5L, summary.get("total"));

        BusinessException bad = assertThrows(BusinessException.class,
                () -> service.therapists("invalid", null));
        assertEquals(400, bad.getCode());
    }

    @Test
    void userManagementExcludesTherapistsAndRejectsTherapistFilter() {
        User p = user(2L, "patient01", "患者甲", "patient", 1);
        User a = user(1L, "admin", "管理员", "admin", 1);
        when(userMapper.selectList(any())).thenReturn(List.of(a, p));

        List<Map<String, Object>> all = service.users(null, null);
        assertEquals(2, all.size());
        assertTrue(all.stream().anyMatch(m -> "patient".equals(m.get("role"))));
        assertTrue(all.stream().anyMatch(m -> "admin".equals(m.get("role"))));
        assertTrue(all.stream().noneMatch(m -> "therapist".equals(m.get("role"))));

        List<Map<String, Object>> patients = service.users("患者", "patient");
        assertEquals(1, patients.size());
        assertEquals("patient01", patients.get(0).get("username"));

        BusinessException e = assertThrows(BusinessException.class,
                () -> service.users(null, "therapist"));
        assertEquals(400, e.getCode());
        assertTrue(e.getMessage().contains("康复师"));
    }

    @Test
    void therapistDisableEnableResetPasswordWriteTraceableRoleLogs() {
        User before = user(4L, "therapist02", "王治疗", "therapist", 1);
        User after = user(4L, "therapist02", "王治疗", "therapist", 0);
        when(userMapper.selectById(4L)).thenReturn(before, after);

        service.updateUserStatus(1L, 4L, 0);

        ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogMapper).insert(captor.capture());
        OperationLog disableLog = captor.getValue();
        assertEquals(1L, disableLog.getOperatorId());
        assertEquals("禁用用户", disableLog.getOperation());
        assertTrue(disableLog.getDetail().contains("康复师"));
        assertTrue(disableLog.getDetail().contains("therapist02"));
        assertTrue(disableLog.getDetail().contains("王治疗"));

        OperationLog resetLog;
        try {
            when(userMapper.selectById(4L)).thenReturn(before);
            service.resetPassword(1L, 4L, null);
            ArgumentCaptor<OperationLog> resetCaptor = ArgumentCaptor.forClass(OperationLog.class);
            verify(operationLogMapper, org.mockito.Mockito.times(2)).insert(resetCaptor.capture());
            resetLog = resetCaptor.getAllValues().get(1);
            assertEquals("重置用户密码", resetLog.getOperation());
            assertTrue(resetLog.getDetail().contains("康复师"));
            assertTrue(resetLog.getDetail().contains("therapist02"));
            assertTrue(resetLog.getDetail().contains("首次登录需改密"));
            // 日志中不记录明文密码
            assertFalse(resetLog.getDetail().contains("123456"));
        } catch (AssertionError e) {
            throw e;
        }
    }

    @Test
    void approveAndRejectAuditWriteOperatorDetail() {
        Therapist pending = therapist(21L, 31L, "pending");
        Therapist approved = therapist(21L, 31L, "approved");
        User u = user(31L, "new_therapist", "新康复师", "therapist", 1);
        when(therapistMapper.selectById(21L)).thenReturn(pending, approved);
        when(userMapper.selectById(31L)).thenReturn(u);

        service.approveAudit(1L, 21L, "资料齐全");

        ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogMapper).insert(captor.capture());
        assertEquals("审核通过康复师注册", captor.getValue().getOperation());
        assertTrue(captor.getValue().getDetail().contains("new_therapist"));
        assertTrue(captor.getValue().getDetail().contains("资料齐全"));
        assertTrue(captor.getValue().getDetail().contains("康复师"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void dictManagementValidatesUniquenessWritesLogsAndKeepsHistory() {
        // 重复编码冲突
        when(dictMapper.selectCount(any())).thenReturn(1L);
        DictRequest duplicate = new DictRequest();
        duplicate.setDictType("injury_part");
        duplicate.setDictCode("knee");
        duplicate.setDictName("膝关节");
        BusinessException conflict = assertThrows(BusinessException.class,
                () -> service.createDict(1L, duplicate));
        assertEquals(409, conflict.getCode());
        verify(dictMapper, never()).insert(any(Dict.class));

        // 非法编码
        DictRequest badCode = new DictRequest();
        badCode.setDictType("injury_part");
        badCode.setDictCode("knee-joint");
        badCode.setDictName("膝关节");
        BusinessException bad = assertThrows(BusinessException.class,
                () -> service.createDict(1L, badCode));
        assertEquals(400, bad.getCode());

        // 正常新增
        when(dictMapper.selectCount(any())).thenReturn(0L);
        List<Dict> savedRef = new ArrayList<>();
        org.mockito.Mockito.doAnswer(inv -> {
            Dict d = inv.getArgument(0);
            d.setId(100L);
            savedRef.add(d);
            return 1;
        }).when(dictMapper).insert(any(Dict.class));
        when(dictMapper.selectById(100L)).thenAnswer(inv -> savedRef.isEmpty() ? null : savedRef.get(0));

        DictRequest create = new DictRequest();
        create.setDictType("injury_part");
        create.setDictCode("ankle");
        create.setDictName("踝关节");
        create.setSort(5);
        create.setEnabled(1);
        Map<String, Object> created = service.createDict(1L, create);
        assertEquals("踝关节", created.get("dictName"));
        assertEquals("受伤部位", created.get("dictTypeText"));

        ArgumentCaptor<OperationLog> logCaptor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogMapper).insert(logCaptor.capture());
        assertEquals("新增字典项", logCaptor.getValue().getOperation());
        assertTrue(logCaptor.getValue().getDetail().contains("ankle"));
        org.mockito.Mockito.clearInvocations(operationLogMapper);

        // 编辑：类型与编码不可改，仅名称/排序/启停
        Dict existing = new Dict();
        existing.setId(100L);
        existing.setDictType("injury_part");
        existing.setDictCode("ankle");
        existing.setDictName("踝关节");
        existing.setSort(5);
        existing.setEnabled(1);
        when(dictMapper.selectById(100L)).thenReturn(existing);
        DictUpdateRequest update = new DictUpdateRequest();
        update.setDictName("踝部");
        update.setSort(8);
        update.setEnabled(0);
        Map<String, Object> updated = service.updateDict(1L, 100L, update);
        assertEquals("踝部", updated.get("dictName"));
        assertEquals(0, updated.get("enabled"));
        ArgumentCaptor<OperationLog> updateLogCaptor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogMapper).insert(updateLogCaptor.capture());
        assertEquals("编辑字典项", updateLogCaptor.getValue().getOperation());
        assertTrue(updateLogCaptor.getValue().getDetail().contains("ankle"));
        assertTrue(updateLogCaptor.getValue().getDetail().contains("踝部"));
        org.mockito.Mockito.clearInvocations(operationLogMapper);

        // 停用后启用（状态未变化时报 409）
        existing.setEnabled(0);
        BusinessException same = assertThrows(BusinessException.class,
                () -> service.setDictEnabled(1L, 100L, 0));
        assertEquals(409, same.getCode());
        Map<String, Object> enabled = service.setDictEnabled(1L, 100L, 1);
        assertEquals(1, enabled.get("enabled"));
        ArgumentCaptor<OperationLog> enableLogCaptor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogMapper).insert(enableLogCaptor.capture());
        assertEquals("启用字典项", enableLogCaptor.getValue().getOperation());
        assertTrue(enableLogCaptor.getValue().getDetail().contains("ankle"));

        // 类型列表统计
        Dict another = new Dict();
        another.setId(101L);
        another.setDictType("knowledge_category");
        another.setDictCode("knee");
        another.setDictName("膝关节康复");
        another.setEnabled(1);
        when(dictMapper.selectList(any())).thenReturn(List.of(existing, another));
        List<Map<String, Object>> types = service.dictTypes();
        assertEquals(2, types.size());
        assertTrue(types.stream().anyMatch(t -> "injury_part".equals(t.get("type")) && "受伤部位".equals(t.get("label"))));
    }

    @Test
    @SuppressWarnings("unchecked")
    void noticeManagementPublishesAndWritesLogs() {
        List<Notice> store = new ArrayList<>();
        org.mockito.Mockito.doAnswer(inv -> {
            Notice n = inv.getArgument(0);
            n.setId(50L);
            n.setCreatedAt(LocalDateTime.of(2026, 12, 24, 9, 0));
            store.add(n);
            return 1;
        }).when(noticeMapper).insert(any(Notice.class));
        when(noticeMapper.selectById(50L)).thenAnswer(inv -> store.isEmpty() ? null : store.get(0));

        NoticeRequest create = new NoticeRequest();
        create.setTitle("系统维护通知");
        create.setContent("今晚 22:00 维护");
        Map<String, Object> draft = service.createNotice(1L, create);
        assertEquals(0, draft.get("enabled"));
        assertEquals(50L, draft.get("id"));

        NoticeRequest publish = new NoticeRequest();
        publish.setTitle("系统维护通知");
        publish.setContent("今晚 22:00 维护，请提前保存数据");
        publish.setEnabled(1);
        Map<String, Object> updated = service.updateNotice(1L, 50L, publish);
        assertEquals(1, updated.get("enabled"));
        assertTrue(String.valueOf(updated.get("content")).contains("提前保存"));

        BusinessException same = assertThrows(BusinessException.class,
                () -> service.setNoticeEnabled(1L, 50L, 1));
        assertEquals(409, same.getCode());

        when(noticeMapper.selectList(any())).thenReturn(new ArrayList<>(store));
        List<Map<String, Object>> found = service.notices("维护");
        assertEquals(1, found.size());
        assertTrue(service.notices("不存在").isEmpty());

        service.deleteNotice(1L, 50L);
        verify(noticeMapper).deleteById(50L);

        ArgumentCaptor<OperationLog> captor = ArgumentCaptor.forClass(OperationLog.class);
        verify(operationLogMapper, org.mockito.Mockito.atLeast(3)).insert(captor.capture());
        List<String> operations = captor.getAllValues().stream().map(OperationLog::getOperation).toList();
        assertTrue(operations.contains("新增公告"));
        assertTrue(operations.contains("编辑公告"));
        assertTrue(operations.contains("删除公告"));
    }

    @Test
    void operationLogsAreReadOnlyFilterableAndIncludeRole() {
        OperationLog log1 = new OperationLog();
        log1.setId(1L);
        log1.setOperatorId(1L);
        log1.setOperation("禁用用户");
        log1.setDetail("账号 康复师 therapist02（王治疗，ID 4）");
        log1.setCreatedAt(LocalDateTime.of(2026, 12, 24, 10, 0));
        OperationLog log2 = new OperationLog();
        log2.setId(2L);
        log2.setOperatorId(1L);
        log2.setOperation("发布公告");
        log2.setDetail("公告 #2《系统维护通知》");
        log2.setCreatedAt(LocalDateTime.of(2026, 12, 24, 11, 0));
        when(operationLogMapper.selectList(any())).thenReturn(List.of(log2, log1));
        when(userMapper.selectById(1L)).thenReturn(user(1L, "admin", "系统管理员", "admin", 1));

        List<Map<String, Object>> logs = service.logs("therapist02", null);
        assertEquals(1, logs.size());
        assertEquals("禁用用户", logs.get(0).get("operation"));
        assertEquals("管理员", logs.get(0).get("operatorRoleText"));
        assertEquals("admin", logs.get(0).get("operatorUsername"));
        assertTrue(String.valueOf(logs.get(0).get("detail")).contains("康复师"));

        List<Map<String, Object>> byOp = service.logs(null, "发布公告");
        assertEquals(2, byOp.size());
        // 操作类型筛选由 QueryWrapper 完成，这里验证 wrapper 参数中带入了操作类型
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<OperationLog>> captor =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper.class);
        verify(operationLogMapper, org.mockito.Mockito.atLeastOnce()).selectList(captor.capture());
        boolean wrapped = captor.getAllValues().stream().anyMatch(w -> {
            // MyBatis-Plus 的参数映射在首次生成 SQL 片段时才填充
            w.getSqlSegment();
            return w.getParamNameValuePairs().values().stream().anyMatch(v -> "发布公告".equals(v));
        });
        assertTrue(wrapped);

        when(operationLogMapper.selectList(any())).thenReturn(new ArrayList<>(List.of(log2, log1)));
        List<String> ops = service.logOperations();
        assertEquals(List.of("发布公告", "禁用用户"), ops);
        assertNotNull(ops);
    }
}
