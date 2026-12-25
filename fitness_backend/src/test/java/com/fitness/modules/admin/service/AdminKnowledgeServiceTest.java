package com.fitness.modules.admin.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.common.BusinessException;
import com.fitness.entity.Dict;
import com.fitness.entity.KnowledgeChunk;
import com.fitness.entity.KnowledgeDoc;
import com.fitness.entity.OperationLog;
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
import com.fitness.modules.admin.dto.KnowledgeRequest;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模块7 管理员端知识库维护单元测试（Mockito，不依赖数据库）：
 * 元数据维护、四态枚举校验、success 必须有正文、仅可阅读文档可启用、
 * 启用/停用、搜索覆盖、删除同步清理知识片段。
 */
class AdminKnowledgeServiceTest {

    private UserMapper userMapper;
    private PatientMapper patientMapper;
    private TherapistMapper therapistMapper;
    private HelpRequestMapper helpRequestMapper;
    private AuthorizationMapper authorizationMapper;
    private KnowledgeDocMapper knowledgeDocMapper;
    private KnowledgeChunkMapper knowledgeChunkMapper;
    private DictMapper dictMapper;
    private OperationLogMapper operationLogMapper;
    private NoticeMapper noticeMapper;
    private AdminService service;

    @BeforeAll
    static void initLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, KnowledgeDoc.class);
        TableInfoHelper.initTableInfo(assistant, KnowledgeChunk.class);
        TableInfoHelper.initTableInfo(assistant, Dict.class);
        TableInfoHelper.initTableInfo(assistant, OperationLog.class);
    }

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        patientMapper = mock(PatientMapper.class);
        therapistMapper = mock(TherapistMapper.class);
        helpRequestMapper = mock(HelpRequestMapper.class);
        authorizationMapper = mock(AuthorizationMapper.class);
        knowledgeDocMapper = mock(KnowledgeDocMapper.class);
        knowledgeChunkMapper = mock(KnowledgeChunkMapper.class);
        dictMapper = mock(DictMapper.class);
        operationLogMapper = mock(OperationLogMapper.class);
        noticeMapper = mock(NoticeMapper.class);

        service = new AdminService(userMapper, patientMapper, therapistMapper, helpRequestMapper,
                authorizationMapper, knowledgeDocMapper, knowledgeChunkMapper, dictMapper, operationLogMapper, noticeMapper);

        lenient().when(dictMapper.selectCount(any())).thenReturn(1L);
        lenient().when(knowledgeDocMapper.updateById(any(KnowledgeDoc.class))).thenReturn(1);
        lenient().when(knowledgeChunkMapper.delete(any())).thenReturn(1);
        lenient().when(knowledgeDocMapper.deleteById(any(java.io.Serializable.class))).thenReturn(1);
        lenient().when(operationLogMapper.insert(any(OperationLog.class))).thenReturn(1);
    }

    private static KnowledgeRequest request(String title, String category, String content,
                                            String status, Integer enabled) {
        KnowledgeRequest r = new KnowledgeRequest();
        r.setTitle(title);
        r.setCategory(category);
        r.setDescription("文档描述");
        r.setContent(content);
        r.setProcessStatus(status);
        r.setEnabled(enabled);
        return r;
    }

    private void stubCreateReturnsSaved(AtomicReference<KnowledgeDoc> saved) {
        doAnswer(inv -> {
            KnowledgeDoc d = inv.getArgument(0);
            d.setId(100L);
            d.setCreatedAt(LocalDateTime.of(2026, 12, 24, 10, 0, 0));
            saved.set(d);
            return 1;
        }).when(knowledgeDocMapper).insert(any(KnowledgeDoc.class));
        when(knowledgeDocMapper.selectById(100L)).thenAnswer(inv -> saved.get());
    }

    private static KnowledgeDoc existing(Long id, String status, Integer enabled, String content) {
        KnowledgeDoc d = new KnowledgeDoc();
        d.setId(id);
        d.setTitle("旧标题");
        d.setCategory("膝关节康复");
        d.setBodyPart("knee");
        d.setInjuryType("前交叉韧带重建");
        d.setRehabStage("recovery");
        d.setTags("膝关节,恢复期");
        d.setDescription("旧描述");
        d.setContent(content);
        d.setSource("旧来源");
        d.setContraindications("旧禁忌");
        d.setProcessStatus(status);
        d.setEnabled(enabled);
        d.setCreatedAt(LocalDateTime.of(2026, 12, 20, 9, 0, 0));
        d.setUpdatedAt(LocalDateTime.of(2026, 12, 20, 9, 0, 0));
        return d;
    }

    @Test
    void createDefaultsPendingDisabledAndNormalizesMetadata() {
        AtomicReference<KnowledgeDoc> saved = new AtomicReference<>();
        stubCreateReturnsSaved(saved);

        KnowledgeRequest req = request(" 新知识文档 ", " 膝关节康复 ", " 这是正文 ", null, null);
        req.setBodyPart(" knee ");
        req.setRehabStage(" recovery ");
        req.setInjuryType(" 前交叉韧带重建 ");
        req.setTags(" 膝关节，术后康复, 膝关节 ");
        req.setSource(" 示例来源 ");
        req.setContraindications(" 避免跑跳 ");

        Map<String, Object> result = service.createKnowledge(1L, req);

        KnowledgeDoc d = saved.get();
        assertNotNull(d);
        assertEquals("新知识文档", d.getTitle());
        assertEquals("膝关节康复", d.getCategory());
        assertEquals("knee", d.getBodyPart());
        assertEquals("recovery", d.getRehabStage());
        assertEquals("前交叉韧带重建", d.getInjuryType());
        assertEquals("膝关节,术后康复", d.getTags());
        assertEquals("这是正文", d.getContent());
        assertEquals("示例来源", d.getSource());
        assertEquals("避免跑跳", d.getContraindications());
        assertEquals("pending", d.getProcessStatus());
        assertEquals(0, d.getEnabled());
        assertNotNull(d.getUpdatedAt());
        assertEquals("pending", result.get("processStatus"));
        assertEquals("待处理", result.get("processStatusText"));
        assertEquals(0, result.get("enabled"));
        assertEquals(List.of("膝关节", "术后康复"), result.get("tags"));
        assertNull(result.get("failureReason"));
    }

    @Test
    void createAllowsSuccessEnabledWhenContentProvided() {
        AtomicReference<KnowledgeDoc> saved = new AtomicReference<>();
        stubCreateReturnsSaved(saved);
        KnowledgeRequest req = request("可阅读文档", "康复常识", "完整正文", "success", 1);

        Map<String, Object> result = service.createKnowledge(1L, req);

        assertEquals("success", saved.get().getProcessStatus());
        assertEquals(1, saved.get().getEnabled());
        assertEquals("处理完成", result.get("processStatusText"));
        assertEquals(1, result.get("enabled"));
    }

    @Test
    void rejectsInvalidStatusesAndSuccessWithoutContent() {
        KnowledgeRequest invalid = request("标题", "康复常识", "正文", "completed", 0);
        BusinessException ex1 = assertThrows(BusinessException.class, () -> service.createKnowledge(1L, invalid));
        assertEquals(400, ex1.getCode());
        assertTrue(ex1.getMessage().contains("pending、processing、success、failed"));

        KnowledgeRequest noContent = request("标题", "康复常识", "   ", "success", 0);
        BusinessException ex2 = assertThrows(BusinessException.class, () -> service.createKnowledge(1L, noContent));
        assertEquals(400, ex2.getCode());
        assertTrue(ex2.getMessage().contains("正文"));

        KnowledgeRequest badDict = request("标题", "康复常识", "正文", "pending", 0);
        badDict.setBodyPart("unknown");
        // 第一次 selectCount 校验分类（通过），第二次校验适用部位编码（不存在）
        when(dictMapper.selectCount(any())).thenReturn(1L, 0L);
        BusinessException ex3 = assertThrows(BusinessException.class, () -> service.createKnowledge(1L, badDict));
        assertEquals(400, ex3.getCode());
        assertTrue(ex3.getMessage().contains("适用部位"));
    }

    @Test
    void rejectsEnablingPendingOrBlankDocument() {
        KnowledgeRequest pending = request("待处理", "康复常识", "正文", "pending", 1);
        BusinessException ex1 = assertThrows(BusinessException.class, () -> service.createKnowledge(1L, pending));
        assertEquals(400, ex1.getCode());
        assertTrue(ex1.getMessage().contains("仅处理状态为 success 且正文非空"));

        KnowledgeRequest blank = request("无正文", "康复常识", " ", "success", 1);
        BusinessException ex2 = assertThrows(BusinessException.class, () -> service.createKnowledge(1L, blank));
        assertEquals(400, ex2.getCode());
        assertTrue(ex2.getMessage().contains("正文"));
    }

    @Test
    void updateMaintainsMetadataAndKeepsStatusWhenNotProvided() {
        KnowledgeDoc doc = existing(1L, "success", 1, "旧正文");
        when(knowledgeDocMapper.selectById(1L)).thenReturn(doc);

        KnowledgeRequest req = request("更新后的标题", "踝关节康复", "更新后的正文", null, null);
        req.setBodyPart("ankle");
        req.setRehabStage("recovery");
        req.setInjuryType("踝关节扭伤");
        req.setTags("踝关节，平衡训练");
        req.setSource("更新来源");
        req.setContraindications("更新禁忌");
        req.setDescription("更新描述");

        Map<String, Object> result = service.updateKnowledge(2L, 1L, req);

        assertEquals("更新后的标题", doc.getTitle());
        assertEquals("踝关节康复", doc.getCategory());
        assertEquals("ankle", doc.getBodyPart());
        assertEquals("更新后的正文", doc.getContent());
        assertEquals("踝关节,平衡训练", doc.getTags());
        assertEquals("success", doc.getProcessStatus());
        assertEquals(1, doc.getEnabled());
        assertTrue(doc.getUpdatedAt().isAfter(LocalDateTime.of(2026, 12, 20, 10, 0, 0)));
        assertEquals("更新后的标题", result.get("title"));
        verify(knowledgeDocMapper).updateById(doc);
    }

    @Test
    void setEnabledDisablesImmediatelyAndRejectsUnreadableEnable() {
        KnowledgeDoc readable = existing(1L, "success", 1, "正文");
        when(knowledgeDocMapper.selectById(1L)).thenReturn(readable);

        Map<String, Object> result = service.setKnowledgeEnabled(2L, 1L, 0);

        assertEquals(0, readable.getEnabled());
        assertEquals("success", readable.getProcessStatus());
        assertEquals(0, result.get("enabled"));
        verify(knowledgeDocMapper).updateById(readable);

        KnowledgeDoc pending = existing(2L, "pending", 0, "正文");
        when(knowledgeDocMapper.selectById(2L)).thenReturn(pending);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.setKnowledgeEnabled(2L, 2L, 1));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("仅处理状态为 success 且正文非空"));
        assertEquals(0, pending.getEnabled());

        KnowledgeDoc blank = existing(3L, "success", 0, "   ");
        when(knowledgeDocMapper.selectById(3L)).thenReturn(blank);
        BusinessException ex2 = assertThrows(BusinessException.class,
                () -> service.setKnowledgeEnabled(2L, 3L, 1));
        assertEquals(400, ex2.getCode());

        KnowledgeDoc already = existing(4L, "success", 1, "正文");
        when(knowledgeDocMapper.selectById(4L)).thenReturn(already);
        BusinessException ex3 = assertThrows(BusinessException.class,
                () -> service.setKnowledgeEnabled(2L, 4L, 1));
        assertEquals(409, ex3.getCode());
    }

    @Test
    void adminSearchCoversTitleDescriptionContentAndTagsAndKeepsInternalDocsVisible() {
        KnowledgeDoc byTitle = existing(1L, "success", 1, "普通正文");
        byTitle.setTitle("平衡训练指南");
        byTitle.setDescription("普通描述");
        byTitle.setTags("普通标签");

        KnowledgeDoc byDescription = existing(2L, "pending", 0, "普通正文");
        byDescription.setTitle("其他标题");
        byDescription.setDescription("包含平衡评估");
        byDescription.setTags("普通标签");

        KnowledgeDoc byContent = existing(3L, "processing", 0, "正文包含平衡练习方法");
        byContent.setTitle("其他标题");
        byContent.setDescription("普通描述");
        byContent.setTags("普通标签");

        KnowledgeDoc byTags = existing(4L, "failed", 0, "普通正文");
        byTags.setTitle("其他标题");
        byTags.setDescription("普通描述");
        byTags.setTags("热身,平衡,恢复");

        KnowledgeDoc unrelated = existing(5L, "success", 0, "普通正文");
        unrelated.setTitle("其他标题");
        unrelated.setDescription("普通描述");
        unrelated.setTags("普通标签");

        when(knowledgeDocMapper.selectList(any()))
                .thenReturn(List.of(byTitle, byDescription, byContent, byTags, unrelated));

        List<Map<String, Object>> result = service.knowledgeList("平衡", null, null, null, null);

        List<Long> ids = result.stream().map(m -> ((Number) m.get("id")).longValue()).toList();
        assertEquals(4, ids.size());
        assertTrue(ids.containsAll(List.of(1L, 2L, 3L, 4L)));
        assertFalse(ids.contains(5L));
        // 管理员端可见所有处理状态（包括患者端不可见的 pending/processing/failed）
        assertTrue(result.stream().anyMatch(m -> "pending".equals(m.get("processStatus"))));
        assertTrue(result.stream().anyMatch(m -> "processing".equals(m.get("processStatus"))));
        assertTrue(result.stream().anyMatch(m -> "failed".equals(m.get("processStatus"))));
        assertTrue(result.stream().allMatch(m -> m.containsKey("processStatusText")));
    }

    @Test
    void deleteRemovesChunksBeforeDocument() {
        KnowledgeDoc doc = existing(1L, "success", 1, "正文");
        when(knowledgeDocMapper.selectById(1L)).thenReturn(doc);

        service.deleteKnowledge(2L, 1L);

        InOrder order = inOrder(knowledgeChunkMapper, knowledgeDocMapper);
        order.verify(knowledgeChunkMapper).delete(any());
        order.verify(knowledgeDocMapper).deleteById(1L);
    }

    @Test
    void aiOpsReturnsUnifiedStatusTextAndFailureReason() {
        KnowledgeDoc failed = existing(1L, "failed", 0, null);
        failed.setTitle("处理失败文档");
        failed.setFailureReason("解析失败：文件格式暂不支持");
        KnowledgeDoc success = existing(2L, "success", 1, "正文");
        success.setTitle("成功文档");
        when(knowledgeDocMapper.selectList(any())).thenReturn(List.of(failed, success));

        Map<String, Object> result = service.aiOps();

        assertEquals(false, result.get("aiEnabled"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> docs = (List<Map<String, Object>>) result.get("docs");
        assertEquals(2, docs.size());
        assertEquals("failed", docs.get(0).get("processStatus"));
        assertEquals("处理失败", docs.get(0).get("processStatusText"));
        assertEquals("解析失败：文件格式暂不支持", docs.get(0).get("failureReason"));
        assertEquals("success", docs.get(1).get("processStatus"));
        assertEquals("处理完成", docs.get(1).get("processStatusText"));
        assertNull(docs.get(1).get("failureReason"));
    }
}
