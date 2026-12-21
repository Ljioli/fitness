package com.fitness.modules.patient.risk;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 模块4 风险规则单元测试（纯 Java，无需数据库）。
 * 覆盖：低/中/高风险样例、阈值边界、连续 3 天、同部位 7 天、否定词、旧记录缺字段与组合规则。
 */
class RiskRulesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 10, 0, 0);

    // ---------- 构造辅助 ----------

    private static RiskContext.DiscomfortData discomfort(Long id, String partCode, String partText,
                                                         String symptomType, String severity,
                                                         Integer painScore, LocalDateTime occurTime,
                                                         String description) {
        RiskContext.DiscomfortData d = new RiskContext.DiscomfortData();
        d.setId(id);
        d.setBodyPartCode(partCode);
        d.setBodyPartText(partText);
        d.setSymptomType(symptomType);
        d.setSeverity(severity);
        d.setPainScore(painScore);
        d.setOccurTime(occurTime);
        d.setDescription(description);
        return d;
    }

    private static RiskContext.DiscomfortData mildKnee(Long id, int daysAgo) {
        return discomfort(id, "knee", "右膝外侧", "pain", "mild", 2,
                NOW.minusDays(daysAgo), "训练后轻微酸胀");
    }

    private static RiskContext.ExerciseData exercise(Integer painBefore, Integer painAfter) {
        RiskContext.ExerciseData e = new RiskContext.ExerciseData();
        e.setId(100L);
        e.setExerciseDate(LocalDate.of(2026, 12, 20));
        e.setExerciseType("慢跑");
        e.setDuration(30);
        e.setIntensity("medium");
        e.setPainBefore(painBefore);
        e.setPainAfter(painAfter);
        e.setCompletionStatus("completed");
        return e;
    }

    private static RiskContext ctx(RiskContext.ExerciseData e, RiskContext.DiscomfortData d,
                                   RiskContext.DiscomfortData... history) {
        RiskContext ctx = new RiskContext();
        ctx.setExercise(e);
        ctx.setDiscomfort(d);
        ctx.setHistory(new ArrayList<>(List.of(history)));
        return ctx;
    }

    // ---------- 1. 低风险 ----------

    @Test
    void noAbnormalityIsLowRisk() {
        RiskContext.DiscomfortData d = discomfort(1L, "knee", "右膝外侧", "pain", "mild", 2,
                NOW, "训练后轻微酸胀，休息后缓解");
        RiskDecision decision = RiskRules.evaluate(ctx(exercise(1, 2), d));
        assertEquals("low", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_LOW_RISK, decision.getRuleCode());
        assertTrue(decision.isLow());
        assertTrue(decision.getReasons().isEmpty());
        assertEquals(RiskRuleConfig.LOW_MESSAGE, decision.getMessage());
        assertEquals(RiskRuleConfig.SUGGESTION_LOW, decision.getSuggestion());
    }

    @Test
    void exerciseOnlyWithoutSymptomsIsLowRisk() {
        RiskDecision decision = RiskRules.evaluate(ctx(exercise(0, 2), null));
        assertEquals("low", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_LOW_RISK, decision.getRuleCode());
    }

    @Test
    void legacyRecordsWithMissingFieldsDoNotTriggerHighRisk() {
        // 旧记录：严重程度轻度、疼痛评分/症状类型/描述为空，训练前后疼痛与完成情况为空
        RiskContext.DiscomfortData legacy = discomfort(1L, "knee", "右膝外侧", null, "mild", null,
                NOW.minusDays(2), null);
        RiskContext.ExerciseData legacyEx = new RiskContext.ExerciseData();
        legacyEx.setId(1L);
        legacyEx.setExerciseType("慢跑");
        RiskDecision decision = RiskRules.evaluate(ctx(legacyEx, legacy));
        assertEquals("low", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_LOW_RISK, decision.getRuleCode());
        assertFalse(decision.isHigh());
        assertFalse(decision.isMedium());
    }

    // ---------- 2. 疼痛评分 >= 7 或重度不适 -> 高风险 ----------

    @Test
    void painScoreAtBoundarySevenIsHighRisk() {
        RiskContext.DiscomfortData d = discomfort(2L, "knee", "右膝", "pain", "moderate", 7,
                NOW, "疼痛明显");
        RiskDecision decision = RiskRules.evaluate(ctx(null, d));
        assertEquals("high", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_HIGH_PAIN_SCORE, decision.getRuleCode());
        assertTrue(decision.hasReason(RiskRuleConfig.RULE_HIGH_PAIN_SCORE));
        assertTrue(decision.getMessage().contains("7/10"));
        assertEquals(RiskRuleConfig.SUGGESTION_HIGH, decision.getSuggestion());
    }

    @Test
    void painScoreSixWithoutOtherRulesIsLowRisk() {
        RiskContext.DiscomfortData d = discomfort(2L, "knee", "右膝", "pain", "moderate", 6,
                NOW, "疼痛中等");
        RiskDecision decision = RiskRules.evaluate(ctx(null, d));
        // 单个中度不适（疼痛 6、无训练疼痛变化、无连续多日、无同部位加重）不触发规则
        assertEquals("low", decision.getRiskLevel());
    }

    @Test
    void severeSeverityIsHighRiskEvenWithLowPainScore() {
        RiskContext.DiscomfortData d = discomfort(3L, "ankle", "右踝", "pain", "severe", 4,
                NOW, "突发剧痛");
        RiskDecision decision = RiskRules.evaluate(ctx(null, d));
        assertEquals("high", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_HIGH_SEVERITY, decision.getRuleCode());
        assertTrue(decision.hasReason(RiskRuleConfig.RULE_HIGH_SEVERITY));
    }

    @Test
    void severeChineseLegacySeverityIsNormalizedAndHighRisk() {
        RiskContext.DiscomfortData d = discomfort(3L, "ankle", "右踝", "pain", "重度", 4,
                NOW, null);
        RiskDecision decision = RiskRules.evaluate(ctx(null, d));
        assertEquals("high", decision.getRiskLevel());
        assertTrue(decision.hasReason(RiskRuleConfig.RULE_HIGH_SEVERITY));
    }

    // ---------- 3. 高风险症状信号 -> 高风险 ----------

    @Test
    void numbnessSymptomIsHighRisk() {
        RiskContext.DiscomfortData d = discomfort(4L, "knee", "右膝", "numbness", "mild", 2,
                NOW, "小腿外侧发麻");
        RiskDecision decision = RiskRules.evaluate(ctx(null, d));
        assertEquals("high", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_HIGH_SYMPTOM_SIGN, decision.getRuleCode());
        assertTrue(decision.getMessage().contains("麻木"));
    }

    @Test
    void moderateOrSevereSwellingIsHighRiskButMildSwellingIsNot() {
        RiskContext.DiscomfortData moderate = discomfort(5L, "ankle", "右踝", "swelling", "moderate", 3,
                NOW, null);
        RiskDecision mediumDecision = RiskRules.evaluate(ctx(null, moderate));
        assertEquals("high", mediumDecision.getRiskLevel());
        assertTrue(mediumDecision.hasReason(RiskRuleConfig.RULE_HIGH_SYMPTOM_SIGN));
        assertTrue(mediumDecision.getMessage().contains("明显肿胀"));

        RiskContext.DiscomfortData mild = discomfort(6L, "ankle", "右踝", "swelling", "mild", 3,
                NOW, "轻微肿胀");
        RiskDecision mildDecision = RiskRules.evaluate(ctx(null, mild));
        assertEquals("low", mildDecision.getRiskLevel());
    }

    @Test
    void highRiskKeywordsInDescriptionAreDetected() {
        RiskContext.DiscomfortData swelling = discomfort(7L, "knee", "右膝", "other", "mild", 3,
                NOW, "训练后局部明显肿胀");
        RiskDecision d1 = RiskRules.evaluate(ctx(null, swelling));
        assertEquals("high", d1.getRiskLevel());
        assertTrue(d1.getMessage().contains("明显肿胀"));

        RiskContext.DiscomfortData weightBearing = discomfort(8L, "ankle", "右踝", "pain", "moderate", 5,
                NOW, "右脚无法负重，不能踩地");
        RiskDecision d2 = RiskRules.evaluate(ctx(null, weightBearing));
        assertEquals("high", d2.getRiskLevel());
        assertTrue(d2.getMessage().contains("无法负重"));

        RiskContext.DiscomfortData fever = discomfort(9L, "knee", "右膝", "other", "moderate", 4,
                NOW, "今天出现发热，体温升高");
        RiskDecision d3 = RiskRules.evaluate(ctx(null, fever));
        assertEquals("high", d3.getRiskLevel());
        assertTrue(d3.getMessage().contains("发热"));
    }

    @Test
    void negatedHighRiskKeywordsDoNotTrigger() {
        RiskContext.DiscomfortData d = discomfort(10L, "knee", "右膝", "pain", "mild", 2,
                NOW, "无明显肿胀，无麻木，未发热，可正常行走");
        RiskDecision decision = RiskRules.evaluate(ctx(null, d));
        assertEquals("low", decision.getRiskLevel());
        assertFalse(decision.hasReason(RiskRuleConfig.RULE_HIGH_SYMPTOM_SIGN));

        RiskContext.DiscomfortData d2 = discomfort(11L, "knee", "右膝", "pain", "mild", 2,
                NOW, "没有明显肿胀，也没有发热");
        assertEquals("low", RiskRules.evaluate(ctx(null, d2)).getRiskLevel());
    }

    // ---------- 4. 训练后疼痛较训练前增加 >= 3 ----------

    @Test
    void painIncreaseByThreeIsMediumRisk() {
        RiskDecision decision = RiskRules.evaluate(ctx(exercise(2, 5), null));
        assertEquals("medium", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_PAIN_INCREASE, decision.getRuleCode());
        assertTrue(decision.getMessage().contains("增加 3 分"));
        assertEquals(RiskRuleConfig.SUGGESTION_MEDIUM, decision.getSuggestion());
    }

    @Test
    void painIncreaseByTwoIsNotTriggered() {
        RiskDecision decision = RiskRules.evaluate(ctx(exercise(2, 4), null));
        assertEquals("low", decision.getRiskLevel());
        assertFalse(decision.hasReason(RiskRuleConfig.RULE_PAIN_INCREASE));
    }

    @Test
    void painIncreaseWithPostPainSevenIsEscalatedToHigh() {
        RiskDecision decision = RiskRules.evaluate(ctx(exercise(4, 7), null));
        assertEquals("high", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_HIGH_PAIN_SCORE, decision.getRuleCode());
        assertTrue(decision.hasReason(RiskRuleConfig.RULE_HIGH_PAIN_SCORE));
        RiskDecision.Reason increase = decision.getReasons().stream()
                .filter(r -> RiskRuleConfig.RULE_PAIN_INCREASE.equals(r.getCode()))
                .findFirst().orElseThrow();
        assertEquals("high", increase.getLevel());
        assertEquals(RiskRuleConfig.SUGGESTION_HIGH, decision.getSuggestion());
    }

    @Test
    void linkedDiscomfortCarriesExercisePainIncreaseIntoDecision() {
        RiskContext.DiscomfortData d = discomfort(12L, "knee", "右膝", "pain", "mild", 2,
                NOW, "训练后酸胀");
        RiskDecision decision = RiskRules.evaluate(ctx(exercise(1, 6), d));
        assertEquals("medium", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_PAIN_INCREASE, decision.getRuleCode());
    }

    @Test
    void missingPainBeforeOrAfterDoesNotTriggerIncreaseRule() {
        // 训练后 8 分本身触发高风险评分规则，但不触发“较训练前增加”规则
        RiskDecision onlyAfter = RiskRules.evaluate(ctx(exercise(null, 8), null));
        assertEquals("high", onlyAfter.getRiskLevel());
        assertFalse(onlyAfter.hasReason(RiskRuleConfig.RULE_PAIN_INCREASE));

        RiskDecision onlyBefore = RiskRules.evaluate(ctx(exercise(3, null), null));
        assertEquals("low", onlyBefore.getRiskLevel());
        assertFalse(onlyBefore.hasReason(RiskRuleConfig.RULE_PAIN_INCREASE));
    }

    // ---------- 5. 连续 3 天中度及以上不适 -> 中风险 ----------

    @Test
    void threeConsecutiveDaysOfModerateOrWorseIsMediumRisk() {
        RiskContext.DiscomfortData current = discomfort(20L, "knee", "右膝", "pain", "moderate", 5,
                NOW, "持续酸痛");
        RiskContext.DiscomfortData day1 = discomfort(21L, "knee", "右膝", "pain", "moderate", 4,
                NOW.minusDays(1), null);
        RiskContext.DiscomfortData day2 = discomfort(22L, "knee", "右膝", "pain", "severe", 6,
                NOW.minusDays(2), null);
        RiskDecision decision = RiskRules.evaluate(ctx(null, current, day1, day2));
        assertEquals("medium", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_CONSECUTIVE_DAYS, decision.getRuleCode());
        assertTrue(decision.getMessage().contains("连续 3 天"));
        assertEquals(RiskRuleConfig.SUGGESTION_MEDIUM, decision.getSuggestion());
    }

    @Test
    void consecutiveDaysBrokenByGapOrMildDayIsNotTriggered() {
        RiskContext.DiscomfortData current = discomfort(20L, "knee", "右膝", "pain", "moderate", 5,
                NOW, null);
        RiskContext.DiscomfortData day1 = discomfort(21L, "knee", "右膝", "pain", "moderate", 4,
                NOW.minusDays(1), null);
        RiskContext.DiscomfortData day2 = discomfort(22L, "knee", "右膝", "pain", "moderate", 4,
                NOW.minusDays(2), null);

        // 间隔一天（缺 D-2）
        RiskDecision gap = RiskRules.evaluate(ctx(null, current, day1,
                discomfort(23L, "knee", "右膝", "pain", "moderate", 4, NOW.minusDays(3), null)));
        assertEquals("low", gap.getRiskLevel());

        // 其中一天为轻度
        RiskContext.DiscomfortData mildDay = discomfort(24L, "knee", "右膝", "pain", "mild", 2,
                NOW.minusDays(2), null);
        RiskDecision mild = RiskRules.evaluate(ctx(null, current, day1, mildDay));
        assertEquals("low", mild.getRiskLevel());
    }

    @Test
    void currentMildDiscomfortDoesNotFormConsecutiveModerateDays() {
        RiskContext.DiscomfortData current = discomfort(20L, "knee", "右膝", "pain", "mild", 2,
                NOW, null);
        RiskContext.DiscomfortData day1 = discomfort(21L, "knee", "右膝", "pain", "moderate", 4,
                NOW.minusDays(1), null);
        RiskContext.DiscomfortData day2 = discomfort(22L, "knee", "右膝", "pain", "moderate", 4,
                NOW.minusDays(2), null);
        RiskDecision decision = RiskRules.evaluate(ctx(null, current, day1, day2));
        assertFalse(decision.hasReason(RiskRuleConfig.RULE_CONSECUTIVE_DAYS));
    }

    // ---------- 6. 同一部位 7 天内不适明显增加 -> 中风险 ----------

    @Test
    void samePartPainIncreaseByTwoWithinSevenDaysIsMediumRisk() {
        RiskContext.DiscomfortData current = discomfort(30L, "knee", "右膝", "pain", "moderate", 5,
                NOW, null);
        RiskContext.DiscomfortData prev = discomfort(31L, "knee", "右膝", "pain", "mild", 3,
                NOW.minusDays(3), null);
        RiskDecision decision = RiskRules.evaluate(ctx(null, current, prev));
        assertEquals("medium", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_SAME_PART_WORSENING, decision.getRuleCode());
        assertTrue(decision.getMessage().contains("增加 2 分"));
    }

    @Test
    void samePartPainIncreaseByOneIsNotTriggered() {
        RiskContext.DiscomfortData current = discomfort(30L, "knee", "右膝", "pain", "mild", 3,
                NOW, null);
        RiskContext.DiscomfortData prev = discomfort(31L, "knee", "右膝", "pain", "mild", 2,
                NOW.minusDays(3), null);
        RiskDecision decision = RiskRules.evaluate(ctx(null, current, prev));
        assertEquals("low", decision.getRiskLevel());
    }

    @Test
    void samePartOutsideSevenDayWindowIsNotCompared() {
        RiskContext.DiscomfortData current = discomfort(30L, "knee", "右膝", "pain", "moderate", 6,
                NOW, null);
        RiskContext.DiscomfortData old = discomfort(31L, "knee", "右膝", "pain", "mild", 2,
                NOW.minusDays(8), null);
        RiskDecision decision = RiskRules.evaluate(ctx(null, current, old));
        assertEquals("low", decision.getRiskLevel());
        assertFalse(decision.hasReason(RiskRuleConfig.RULE_SAME_PART_WORSENING));
    }

    @Test
    void differentBodyPartIsNotCompared() {
        RiskContext.DiscomfortData current = discomfort(30L, "knee", "右膝", "pain", "moderate", 6,
                NOW, null);
        RiskContext.DiscomfortData ankle = discomfort(31L, "ankle", "右踝", "pain", "mild", 2,
                NOW.minusDays(2), null);
        RiskDecision decision = RiskRules.evaluate(ctx(null, current, ankle));
        assertEquals("low", decision.getRiskLevel());
        assertFalse(decision.hasReason(RiskRuleConfig.RULE_SAME_PART_WORSENING));
    }

    @Test
    void samePartSeverityUpWithNonDecreasingPainIsMediumRisk() {
        RiskContext.DiscomfortData current = discomfort(30L, "knee", "右膝", "pain", "moderate", 4,
                NOW, null);
        RiskContext.DiscomfortData prev = discomfort(31L, "knee", "右膝", "pain", "mild", 3,
                NOW.minusDays(2), null);
        RiskDecision decision = RiskRules.evaluate(ctx(null, current, prev));
        assertEquals("medium", decision.getRiskLevel());
        assertTrue(decision.hasReason(RiskRuleConfig.RULE_SAME_PART_WORSENING));
        assertTrue(decision.getMessage().contains("程度由轻度升至中度"));

        // 程度上升但疼痛下降，不判定为“明显增加”
        RiskContext.DiscomfortData current2 = discomfort(32L, "knee", "右膝", "pain", "moderate", 2,
                NOW, null);
        RiskDecision decision2 = RiskRules.evaluate(ctx(null, current2, prev));
        assertEquals("low", decision2.getRiskLevel());
    }

    @Test
    void otherBodyPartIsComparedByText() {
        RiskContext.DiscomfortData current = discomfort(40L, "other", "右大腿后侧", "pain", "moderate", 6,
                NOW, null);
        RiskContext.DiscomfortData sameTextPrev = discomfort(41L, "other", "右大腿后侧", "pain", "mild", 3,
                NOW.minusDays(2), null);
        RiskContext.DiscomfortData otherTextPrev = discomfort(42L, "other", "左前臂", "pain", "mild", 1,
                NOW.minusDays(1), null);
        RiskDecision decision = RiskRules.evaluate(ctx(null, current, sameTextPrev, otherTextPrev));
        assertEquals("medium", decision.getRiskLevel());
        assertTrue(decision.hasReason(RiskRuleConfig.RULE_SAME_PART_WORSENING));
    }

    // ---------- 7. 组合规则：取最高风险等级，保留全部原因 ----------

    @Test
    void combinedRulesChooseHighestLevelAndKeepAllReasons() {
        RiskContext.DiscomfortData current = discomfort(50L, "knee", "右膝", "pain", "moderate", 6,
                NOW, "伴随麻木感");
        RiskContext.DiscomfortData day1 = discomfort(51L, "knee", "右膝", "pain", "moderate", 4,
                NOW.minusDays(1), null);
        RiskContext.DiscomfortData day2 = discomfort(52L, "knee", "右膝", "pain", "moderate", 3,
                NOW.minusDays(2), null);
        RiskDecision decision = RiskRules.evaluate(ctx(exercise(1, 5), current, day1, day2));
        assertEquals("high", decision.getRiskLevel());
        assertEquals(RiskRuleConfig.RULE_HIGH_SYMPTOM_SIGN, decision.getRuleCode());
        assertTrue(decision.hasReason(RiskRuleConfig.RULE_HIGH_SYMPTOM_SIGN));
        assertTrue(decision.hasReason(RiskRuleConfig.RULE_PAIN_INCREASE));
        assertTrue(decision.hasReason(RiskRuleConfig.RULE_CONSECUTIVE_DAYS));
        assertTrue(decision.hasReason(RiskRuleConfig.RULE_SAME_PART_WORSENING));
        assertEquals(RiskRuleConfig.SUGGESTION_HIGH, decision.getSuggestion());
        assertFalse(decision.getMessage().toLowerCase().contains("确诊"));
    }
}
