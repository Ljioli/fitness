package com.fitness.modules.patient.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fitness.common.BusinessException;
import com.fitness.entity.HelpRequest;
import com.fitness.entity.RiskAlert;
import com.fitness.mapper.HelpRequestMapper;
import com.fitness.mapper.RiskAlertMapper;
import com.fitness.modules.patient.risk.RiskDecision;
import com.fitness.modules.patient.risk.RiskRuleConfig;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * RiskService 去重与状态流转单元测试（Mockito 模拟 Mapper，不依赖数据库）。
 * 验证：同一来源只保留一条预警；重复评估/编辑不新增；状态按规则变化。
 */
class RiskServiceTest {

    private RiskAlertMapper mapper;
    private HelpRequestMapper helpRequestMapper;
    private RiskService service;
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 20, 10, 0, 0);

    @BeforeAll
    static void initLambdaCache() {
        // 单元测试不启动 Spring 容器，手动初始化 MyBatis-Plus 实体列缓存（供 LambdaQueryWrapper/LambdaUpdateWrapper 使用）
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), RiskAlert.class);
    }

    @BeforeEach
    void setUp() {
        mapper = mock(RiskAlertMapper.class);
        helpRequestMapper = mock(HelpRequestMapper.class);
        service = new RiskService(mapper, null, null, null, helpRequestMapper, null, null, null);
        when(mapper.insert(any(RiskAlert.class))).thenReturn(1);
        when(mapper.update(isNull(), any())).thenReturn(1);
    }

    private static RiskDecision decision(String level, String rule) {
        RiskDecision d = new RiskDecision();
        d.setRiskLevel(level);
        d.setRuleCode(rule);
        d.setMessage("测试原因-" + rule);
        d.setSuggestion("测试建议-" + level);
        return d;
    }

    private static RiskAlert existing(Long id, String level, String rule, String status) {
        RiskAlert a = new RiskAlert();
        a.setId(id);
        a.setPatientId(1L);
        a.setSourceType(RiskService.SOURCE_DISCOMFORT);
        a.setSourceId(10L);
        a.setRiskLevel(level);
        a.setRuleCode(rule);
        a.setMessage("旧原因");
        a.setSuggestion("旧建议");
        a.setStatus(status);
        a.setSourceSummary("旧摘要");
        a.setCreatedAt(LocalDateTime.of(2026, 12, 19, 9, 0, 0));
        a.setUpdatedAt(LocalDateTime.of(2026, 12, 19, 9, 0, 0));
        return a;
    }

    @Test
    void newHighAlertStartsPendingAndNewLowAlertStartsNoAction() {
        when(mapper.selectOne(any())).thenReturn(null);

        RiskAlert high = service.upsert(1L, RiskService.SOURCE_DISCOMFORT, 10L,
                decision(RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_PAIN_SCORE),
                "不适：右膝疼痛 8/10", now);
        ArgumentCaptor<RiskAlert> captor = ArgumentCaptor.forClass(RiskAlert.class);
        verify(mapper).insert(captor.capture());
        RiskAlert inserted = captor.getValue();
        assertEquals(RiskService.STATUS_PENDING, inserted.getStatus());
        assertEquals(RiskRuleConfig.LEVEL_HIGH, inserted.getRiskLevel());
        assertEquals(1L, inserted.getPatientId());
        assertEquals(RiskService.SOURCE_DISCOMFORT, inserted.getSourceType());
        assertEquals(10L, inserted.getSourceId());
        assertEquals("不适：右膝疼痛 8/10", inserted.getSourceSummary());
        assertEquals(now, inserted.getCreatedAt());
        assertEquals(RiskService.STATUS_PENDING, high.getStatus());

        reset(mapper);
        when(mapper.insert(any(RiskAlert.class))).thenReturn(1);
        when(mapper.selectOne(any())).thenReturn(null);
        RiskAlert low = service.upsert(1L, RiskService.SOURCE_EXERCISE, 11L,
                decision(RiskRuleConfig.LEVEL_LOW, RiskRuleConfig.RULE_LOW_RISK),
                "运动：慢跑", now);
        assertEquals(RiskService.STATUS_NO_ACTION, low.getStatus());
    }

    @Test
    void repeatedEvaluationOfSameSourceUpdatesWithoutInsertingDuplicate() {
        RiskAlert old = existing(5L, RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_PAIN_SCORE,
                RiskService.STATUS_PENDING);
        when(mapper.selectOne(any())).thenReturn(old);

        RiskDecision same = decision(RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_PAIN_SCORE);
        same.setMessage("新原因");
        RiskAlert result = service.upsert(1L, RiskService.SOURCE_DISCOMFORT, 10L, same, "新摘要", now);

        verify(mapper, never()).insert(any(RiskAlert.class));
        verify(mapper).update(isNull(), any());
        assertEquals(5L, result.getId());
        assertEquals(RiskService.STATUS_PENDING, result.getStatus());
        assertEquals("新原因", result.getMessage());
        assertEquals("新摘要", result.getSourceSummary());
        assertEquals(now, result.getUpdatedAt());
    }

    @Test
    void editingHandledAlertToLowRiskBecomesNoActionAndClearsHandler() {
        RiskAlert old = existing(5L, RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_PAIN_SCORE,
                RiskService.STATUS_HANDLED);
        old.setHandledBy(3L);
        old.setHandledAt(now.minusHours(1));
        old.setHandleNote("已电话沟通");
        when(mapper.selectOne(any())).thenReturn(old);

        RiskAlert result = service.upsert(1L, RiskService.SOURCE_DISCOMFORT, 10L,
                decision(RiskRuleConfig.LEVEL_LOW, RiskRuleConfig.RULE_LOW_RISK), "新摘要", now);

        verify(mapper, never()).insert(any(RiskAlert.class));
        verify(mapper).update(isNull(), any());
        assertEquals(RiskService.STATUS_NO_ACTION, result.getStatus());
        assertEquals(RiskRuleConfig.LEVEL_LOW, result.getRiskLevel());
        assertNull(result.getHandledBy());
        assertNull(result.getHandledAt());
        assertNull(result.getHandleNote());
    }

    @Test
    void editingHandledHighAlertToDifferentHighRuleResetsToPending() {
        RiskAlert old = existing(5L, RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_PAIN_SCORE,
                RiskService.STATUS_HANDLED);
        old.setHandledBy(3L);
        old.setHandledAt(now.minusHours(1));
        old.setHandleNote("已处理");
        when(mapper.selectOne(any())).thenReturn(old);

        RiskAlert result = service.upsert(1L, RiskService.SOURCE_DISCOMFORT, 10L,
                decision(RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_SYMPTOM_SIGN), "新摘要", now);

        assertEquals(RiskService.STATUS_PENDING, result.getStatus());
        assertEquals(RiskRuleConfig.RULE_HIGH_SYMPTOM_SIGN, result.getRuleCode());
        assertNull(result.getHandledBy());
        assertNull(result.getHandledAt());
        assertNull(result.getHandleNote());
    }

    @Test
    void editingHandledHighAlertToUnchangedLevelAndRuleKeepsHandled() {
        RiskAlert old = existing(5L, RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_PAIN_SCORE,
                RiskService.STATUS_HANDLED);
        old.setHandledBy(3L);
        old.setHandledAt(now.minusHours(1));
        old.setHandleNote("已处理");
        when(mapper.selectOne(any())).thenReturn(old);

        RiskAlert result = service.upsert(1L, RiskService.SOURCE_DISCOMFORT, 10L,
                decision(RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_PAIN_SCORE), "新摘要", now);

        assertEquals(RiskService.STATUS_HANDLED, result.getStatus());
        assertEquals(3L, result.getHandledBy());
        assertEquals("已处理", result.getHandleNote());
    }

    @Test
    void editingHelpRequestedAlertKeepsHelpRequestedAndHelpRequestLink() {
        RiskAlert old = existing(5L, RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_PAIN_SCORE,
                RiskService.STATUS_HELP_REQUESTED);
        old.setHelpRequestId(7L);
        when(mapper.selectOne(any())).thenReturn(old);

        RiskAlert result = service.upsert(1L, RiskService.SOURCE_DISCOMFORT, 10L,
                decision(RiskRuleConfig.LEVEL_MEDIUM, RiskRuleConfig.RULE_PAIN_INCREASE), "新摘要", now);

        assertEquals(RiskService.STATUS_HELP_REQUESTED, result.getStatus());
        assertEquals(7L, result.getHelpRequestId());
        assertEquals(RiskRuleConfig.LEVEL_MEDIUM, result.getRiskLevel());
    }

    @Test
    void editingLowAlertToMediumRiskBecomesPending() {
        RiskAlert old = existing(5L, RiskRuleConfig.LEVEL_LOW, RiskRuleConfig.RULE_LOW_RISK,
                RiskService.STATUS_NO_ACTION);
        when(mapper.selectOne(any())).thenReturn(old);

        RiskAlert result = service.upsert(1L, RiskService.SOURCE_DISCOMFORT, 10L,
                decision(RiskRuleConfig.LEVEL_MEDIUM, RiskRuleConfig.RULE_PAIN_INCREASE), "新摘要", now);

        assertEquals(RiskService.STATUS_PENDING, result.getStatus());
        assertEquals(RiskRuleConfig.LEVEL_MEDIUM, result.getRiskLevel());
    }

    @Test
    void closeBySourceMarksAlertClosedOnlyOnce() {
        RiskAlert old = existing(5L, RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_PAIN_SCORE,
                RiskService.STATUS_PENDING);
        when(mapper.selectOne(any())).thenReturn(old);

        service.closeBySource(1L, RiskService.SOURCE_DISCOMFORT, 10L);
        verify(mapper).update(isNull(), any());

        reset(mapper);
        old.setStatus(RiskService.STATUS_CLOSED);
        when(mapper.selectOne(any())).thenReturn(old);
        service.closeBySource(1L, RiskService.SOURCE_DISCOMFORT, 10L);
        verify(mapper, never()).update(isNull(), any());
    }

    @Test
    void helpRequestOnlyAllowedForPendingMediumOrHighAlert() {
        RiskAlert alert = existing(5L, RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_PAIN_SCORE,
                RiskService.STATUS_PENDING);
        when(mapper.selectById(5L)).thenReturn(alert);
        assertEquals(5L, service.requireHelpableAlert(1L, 5L).getId());

        alert.setStatus(RiskService.STATUS_HELP_REQUESTED);
        BusinessException e1 = assertThrows(BusinessException.class,
                () -> service.requireHelpableAlert(1L, 5L));
        assertEquals(409, e1.getCode());

        alert.setStatus(RiskService.STATUS_HANDLED);
        BusinessException e2 = assertThrows(BusinessException.class,
                () -> service.requireHelpableAlert(1L, 5L));
        assertEquals(409, e2.getCode());

        alert.setStatus(RiskService.STATUS_CLOSED);
        BusinessException e3 = assertThrows(BusinessException.class,
                () -> service.requireHelpableAlert(1L, 5L));
        assertEquals(409, e3.getCode());

        alert.setStatus(RiskService.STATUS_PENDING);
        alert.setRiskLevel(RiskRuleConfig.LEVEL_LOW);
        alert.setStatus(RiskService.STATUS_NO_ACTION);
        BusinessException e4 = assertThrows(BusinessException.class,
                () -> service.requireHelpableAlert(1L, 5L));
        assertEquals(400, e4.getCode());

        // 其他患者的预警不可操作
        alert.setRiskLevel(RiskRuleConfig.LEVEL_HIGH);
        alert.setStatus(RiskService.STATUS_PENDING);
        BusinessException e5 = assertThrows(BusinessException.class,
                () -> service.requireHelpableAlert(2L, 5L));
        assertEquals(404, e5.getCode());
    }

    // ---------- 状态边界：已求助后编辑记录不得重复一键求助 ----------

    private static HelpRequest request(Long id, String status) {
        HelpRequest r = new HelpRequest();
        r.setId(id);
        r.setStatus(status);
        return r;
    }

    @Test
    void editingBackToMediumKeepsHelpRequestedWhileLinkedRequestStillActive() {
        // 已一键求助 -> 编辑降为低风险 -> 再升回中风险，原求助仍在服务中
        RiskAlert old = existing(5L, RiskRuleConfig.LEVEL_LOW, RiskRuleConfig.RULE_LOW_RISK,
                RiskService.STATUS_NO_ACTION);
        old.setHelpRequestId(7L);
        when(mapper.selectOne(any())).thenReturn(old);
        when(helpRequestMapper.selectById(7L)).thenReturn(request(7L, "serving"));

        RiskAlert result = service.upsert(1L, RiskService.SOURCE_DISCOMFORT, 10L,
                decision(RiskRuleConfig.LEVEL_MEDIUM, RiskRuleConfig.RULE_PAIN_INCREASE), "新摘要", now);

        assertEquals(RiskService.STATUS_HELP_REQUESTED, result.getStatus());
        assertEquals(7L, result.getHelpRequestId());
        when(mapper.selectById(5L)).thenReturn(result);
        // 状态仍为“已求助”，患者端不会出现第二个一键求助入口
        BusinessException e = assertThrows(BusinessException.class,
                () -> service.requireHelpableAlert(1L, 5L));
        assertEquals(409, e.getCode());
    }

    @Test
    void editingBackToMediumAfterRequestCompletedBecomesPendingWithoutHelpLink() {
        RiskAlert old = existing(5L, RiskRuleConfig.LEVEL_LOW, RiskRuleConfig.RULE_LOW_RISK,
                RiskService.STATUS_NO_ACTION);
        old.setHelpRequestId(7L);
        when(mapper.selectOne(any())).thenReturn(old);
        when(helpRequestMapper.selectById(7L)).thenReturn(request(7L, "completed"));

        RiskAlert result = service.upsert(1L, RiskService.SOURCE_DISCOMFORT, 10L,
                decision(RiskRuleConfig.LEVEL_MEDIUM, RiskRuleConfig.RULE_PAIN_INCREASE), "新摘要", now);

        assertEquals(RiskService.STATUS_PENDING, result.getStatus());
        assertNull(result.getHelpRequestId());
    }

    @Test
    void helpRequestRejectedWhenSourceAlertStillLinkedToActiveRequest() {
        RiskAlert alert = existing(5L, RiskRuleConfig.LEVEL_HIGH, RiskRuleConfig.RULE_HIGH_PAIN_SCORE,
                RiskService.STATUS_PENDING);
        alert.setHelpRequestId(7L);
        when(mapper.selectById(5L)).thenReturn(alert);
        when(helpRequestMapper.selectById(7L)).thenReturn(request(7L, "pending"));

        BusinessException e = assertThrows(BusinessException.class,
                () -> service.requireHelpableAlert(1L, 5L));
        assertEquals(409, e.getCode());
    }
}
