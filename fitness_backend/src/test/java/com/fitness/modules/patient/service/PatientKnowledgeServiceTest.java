package com.fitness.modules.patient.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.common.BusinessException;
import com.fitness.entity.Dict;
import com.fitness.entity.KnowledgeDoc;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 模块7 患者端知识库单元测试（Mockito，不依赖数据库）：
 * 可见性过滤、字段白名单、正文详情、关键词搜索（标题/描述/正文/标签）、
 * 部位/阶段/分类筛选、档案相关推荐排序与推荐依据。
 */
class PatientKnowledgeServiceTest {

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
        TableInfoHelper.initTableInfo(assistant, KnowledgeDoc.class);
        TableInfoHelper.initTableInfo(assistant, Patient.class);
        TableInfoHelper.initTableInfo(assistant, Dict.class);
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
        patient.setInjuryPart("knee");
        patient.setInjuryType("前交叉韧带重建术后");
        patient.setRehabStage("recovery");
        lenient().when(patientMapper.selectOne(any())).thenReturn(patient);

        lenient().when(rehabProfileSupport.dictName(anyString(), nullable(String.class)))
                .thenAnswer(inv -> {
                    String type = inv.getArgument(0);
                    String code = inv.getArgument(1);
                    if (code == null) {
                        return null;
                    }
                    if ("injury_part".equals(type)) {
                        if ("knee".equals(code)) return "膝关节";
                        if ("ankle".equals(code)) return "踝关节";
                    }
                    if ("rehab_stage".equals(type)) {
                        if ("recovery".equals(code)) return "恢复期";
                        if ("acute".equals(code)) return "急性期";
                    }
                    return code;
                });
    }

    private static KnowledgeDoc doc(Long id, String title, String status, Integer enabled,
                                    String content, String part, String stage, String type,
                                    String tags, String description) {
        KnowledgeDoc d = new KnowledgeDoc();
        d.setId(id);
        d.setTitle(title);
        d.setCategory("膝关节康复");
        d.setBodyPart(part);
        d.setRehabStage(stage);
        d.setInjuryType(type);
        d.setTags(tags);
        d.setDescription(description);
        d.setContent(content);
        d.setSource("测试来源");
        d.setContraindications("测试禁忌");
        d.setProcessStatus(status);
        d.setEnabled(enabled);
        d.setCreatedAt(LocalDateTime.of(2026, 12, 20, 9, 0, 0));
        d.setUpdatedAt(LocalDateTime.of(2026, 12, 24, 10, 0, 0).plusMinutes(id == null ? 0 : id));
        return d;
    }

    private static KnowledgeDoc readable(Long id, String title) {
        return doc(id, title, "success", 1, "这是知识正文内容", "knee", "recovery",
                "前交叉韧带重建", "膝关节,恢复期", "文档描述");
    }

    @Test
    void listReturnsOnlyReadableDocsAndHidesInternalFields() {
        List<KnowledgeDoc> docs = new ArrayList<>();
        docs.add(readable(1L, "可阅读文档"));
        docs.add(doc(2L, "待处理文档", "pending", 1, "正文", "knee", "recovery", null, null, "描述"));
        docs.add(doc(3L, "处理中文档", "processing", 1, "正文", "knee", "recovery", null, null, "描述"));
        docs.add(doc(4L, "已停用文档", "success", 0, "正文", "knee", "recovery", null, null, "描述"));
        docs.add(doc(5L, "失败文档", "failed", 1, "正文", "knee", "recovery", null, null, "描述"));
        docs.add(doc(6L, "正文为空白文档", "success", 1, "   ", "knee", "recovery", null, null, "描述"));
        when(knowledgeDocMapper.selectList(any())).thenReturn(docs);

        List<Map<String, Object>> result = service.knowledgeList(userId, null, null, null, null, null);

        assertEquals(1, result.size());
        Map<String, Object> item = result.get(0);
        assertEquals(1L, item.get("id"));
        assertEquals("可阅读文档", item.get("title"));
        assertEquals("膝关节", item.get("bodyPartText"));
        assertEquals("恢复期", item.get("rehabStageText"));
        assertEquals(List.of("膝关节", "恢复期"), item.get("tags"));
        assertFalse(item.containsKey("processStatus"));
        assertFalse(item.containsKey("status"));
        assertFalse(item.containsKey("failureReason"));
        assertFalse(item.containsKey("enabled"));
        assertFalse(item.containsKey("content"));
    }

    @Test
    void detailReturnsFullContentAndMetadataWithoutInternalStatus() {
        when(knowledgeDocMapper.selectById(1L)).thenReturn(readable(1L, "可阅读文档"));

        Map<String, Object> detail = service.knowledgeDetail(userId, 1L);

        assertEquals("这是知识正文内容", detail.get("content"));
        assertEquals("测试来源", detail.get("source"));
        assertEquals("测试禁忌", detail.get("contraindications"));
        assertEquals("文档描述", detail.get("description"));
        assertNotNull(detail.get("updatedAt"));
        assertFalse(detail.containsKey("processStatus"));
        assertFalse(detail.containsKey("failureReason"));
        assertTrue((Boolean) detail.get("recommended"));
        assertTrue(String.valueOf(detail.get("recommendReason")).contains("适用部位相符（膝关节）"));
    }

    @Test
    void detailRejectsDisabledPendingFailedAndBlankContent() {
        when(knowledgeDocMapper.selectById(2L))
                .thenReturn(doc(2L, "已停用", "success", 0, "正文", "knee", "recovery", null, null, "描述"));
        when(knowledgeDocMapper.selectById(3L))
                .thenReturn(doc(3L, "待处理", "pending", 1, "正文", "knee", "recovery", null, null, "描述"));
        when(knowledgeDocMapper.selectById(4L))
                .thenReturn(doc(4L, "失败", "failed", 1, "正文", "knee", "recovery", null, null, "描述"));
        when(knowledgeDocMapper.selectById(5L))
                .thenReturn(doc(5L, "空白正文", "success", 1, " ", "knee", "recovery", null, null, "描述"));
        when(knowledgeDocMapper.selectById(6L)).thenReturn(null);

        for (Long id : List.of(2L, 3L, 4L, 5L, 6L)) {
            BusinessException ex = assertThrows(BusinessException.class, () -> service.knowledgeDetail(userId, id));
            assertEquals(404, ex.getCode());
        }
    }

    @Test
    void keywordSearchCoversTitleDescriptionContentAndTags() {
        KnowledgeDoc byTitle = readable(1L, "平衡训练入门");
        byTitle.setDescription("其他说明");
        byTitle.setContent("其他正文");
        byTitle.setTags("其他标签");

        KnowledgeDoc byDescription = readable(2L, "踝关节恢复");
        byDescription.setDescription("包含平衡相关内容");
        byDescription.setContent("其他正文");
        byDescription.setTags("其他标签");

        KnowledgeDoc byContent = readable(3L, "力量训练");
        byContent.setDescription("其他说明");
        byContent.setContent("训练后半段加入平衡练习");
        byContent.setTags("其他标签");

        KnowledgeDoc byTags = readable(4L, "热身与放松");
        byTags.setDescription("其他说明");
        byTags.setContent("其他正文");
        byTags.setTags("热身,平衡,恢复");

        when(knowledgeDocMapper.selectList(any()))
                .thenReturn(List.of(byTitle, byDescription, byContent, byTags, readable(5L, "无关文档")));

        List<Map<String, Object>> result = service.knowledgeList(userId, "平衡", null, null, null, null);

        List<Long> ids = result.stream().map(m -> ((Number) m.get("id")).longValue()).toList();
        assertEquals(4, ids.size());
        assertTrue(ids.containsAll(List.of(1L, 2L, 3L, 4L)));
        assertFalse(ids.contains(5L));
    }

    @Test
    void filtersByBodyPartStageCategoryAndCombines() {
        KnowledgeDoc kneeRecovery = readable(1L, "膝恢复期");
        kneeRecovery.setCategory("膝关节康复");
        kneeRecovery.setBodyPart("knee");
        kneeRecovery.setRehabStage("recovery");

        KnowledgeDoc kneeAcute = readable(2L, "膝急性期");
        kneeAcute.setCategory("膝关节康复");
        kneeAcute.setBodyPart("knee");
        kneeAcute.setRehabStage("acute");

        KnowledgeDoc ankleRecovery = readable(3L, "踝恢复期");
        ankleRecovery.setCategory("踝关节康复");
        ankleRecovery.setBodyPart("ankle");
        ankleRecovery.setRehabStage("recovery");

        when(knowledgeDocMapper.selectList(any()))
                .thenReturn(List.of(kneeRecovery, kneeAcute, ankleRecovery));

        assertEquals(List.of(1L, 2L), ids(service.knowledgeList(userId, null, "knee", null, null, null)));
        assertEquals(List.of(1L, 3L), ids(service.knowledgeList(userId, null, null, "recovery", null, null)));
        assertEquals(List.of(3L), ids(service.knowledgeList(userId, null, null, null, "踝关节康复", null)));
        assertEquals(List.of(1L), ids(service.knowledgeList(userId, null, "knee", "recovery", "膝关节康复", null)));
        assertEquals(3, service.knowledgeList(userId, null, "全部", "all", "全部", null).size());
    }

    @Test
    void recommendationSortsRelevantFirstAndExplainsBasis() {
        KnowledgeDoc best = readable(1L, "膝恢复期匹配");
        best.setBodyPart("knee");
        best.setRehabStage("recovery");
        best.setInjuryType("前交叉韧带重建");
        best.setCategory("膝关节康复");

        KnowledgeDoc partOnly = readable(2L, "仅部位匹配");
        partOnly.setBodyPart("knee");
        partOnly.setRehabStage("acute");
        partOnly.setInjuryType("其他损伤");
        partOnly.setCategory("膝关节康复");

        KnowledgeDoc stageOnly = readable(3L, "仅阶段匹配");
        stageOnly.setBodyPart("ankle");
        stageOnly.setRehabStage("recovery");
        stageOnly.setInjuryType("踝关节扭伤");
        stageOnly.setCategory("踝关节康复");

        KnowledgeDoc unrelated = readable(4L, "通用知识");
        unrelated.setBodyPart(null);
        unrelated.setRehabStage(null);
        unrelated.setInjuryType(null);
        unrelated.setCategory("康复常识");

        // 故意打乱 Mapper 返回顺序，验证服务层按相关度排序
        when(knowledgeDocMapper.selectList(any())).thenReturn(List.of(unrelated, stageOnly, partOnly, best));

        List<Map<String, Object>> all = service.knowledgeList(userId, null, null, null, null, null);
        assertEquals(List.of(1L, 2L, 3L, 4L), ids(all));

        Map<String, Object> first = all.get(0);
        assertEquals(true, first.get("recommended"));
        assertEquals(120, first.get("recommendScore"));
        assertEquals("与您的膝关节、恢复期相关", first.get("recommendLabel"));
        String reason = String.valueOf(first.get("recommendReason"));
        assertTrue(reason.contains("适用部位相符（膝关节）"));
        assertTrue(reason.contains("损伤类型相符（前交叉韧带重建）"));
        assertTrue(reason.contains("康复阶段相符（恢复期）"));

        Map<String, Object> last = all.get(3);
        assertEquals(false, last.get("recommended"));
        assertEquals("", last.get("recommendLabel"));
        assertEquals("", last.get("recommendReason"));
        assertNull(last.get("injuryType"));

        List<Map<String, Object>> onlyRec = service.knowledgeList(userId, null, null, null, null, true);
        assertEquals(List.of(1L, 2L, 3L), ids(onlyRec));
    }

    private static List<Long> ids(List<Map<String, Object>> list) {
        return list.stream().map(m -> ((Number) m.get("id")).longValue()).toList();
    }
}
