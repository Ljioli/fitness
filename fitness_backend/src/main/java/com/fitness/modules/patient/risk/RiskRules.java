package com.fitness.modules.patient.risk;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.fitness.modules.patient.risk.RiskRuleConfig.CONSECUTIVE_DAYS;
import static com.fitness.modules.patient.risk.RiskRuleConfig.HIGH_PAIN_SCORE;
import static com.fitness.modules.patient.risk.RiskRuleConfig.HIGH_RISK_SYMPTOM_KEYWORDS;
import static com.fitness.modules.patient.risk.RiskRuleConfig.LEVEL_HIGH;
import static com.fitness.modules.patient.risk.RiskRuleConfig.LEVEL_LOW;
import static com.fitness.modules.patient.risk.RiskRuleConfig.LEVEL_MEDIUM;
import static com.fitness.modules.patient.risk.RiskRuleConfig.LOW_MESSAGE;
import static com.fitness.modules.patient.risk.RiskRuleConfig.NEGATION_WORDS;
import static com.fitness.modules.patient.risk.RiskRuleConfig.PAIN_INCREASE_THRESHOLD;
import static com.fitness.modules.patient.risk.RiskRuleConfig.RULE_CONSECUTIVE_DAYS;
import static com.fitness.modules.patient.risk.RiskRuleConfig.RULE_HIGH_PAIN_SCORE;
import static com.fitness.modules.patient.risk.RiskRuleConfig.RULE_HIGH_SEVERITY;
import static com.fitness.modules.patient.risk.RiskRuleConfig.RULE_HIGH_SYMPTOM_SIGN;
import static com.fitness.modules.patient.risk.RiskRuleConfig.RULE_LOW_RISK;
import static com.fitness.modules.patient.risk.RiskRuleConfig.RULE_PAIN_INCREASE;
import static com.fitness.modules.patient.risk.RiskRuleConfig.RULE_SAME_PART_WORSENING;
import static com.fitness.modules.patient.risk.RiskRuleConfig.SAME_PART_PAIN_INCREASE;
import static com.fitness.modules.patient.risk.RiskRuleConfig.SAME_PART_WINDOW_DAYS;
import static com.fitness.modules.patient.risk.RiskRuleConfig.SEVERITY_SEVERE;
import static com.fitness.modules.patient.risk.RiskRuleConfig.SUGGESTION_HIGH;
import static com.fitness.modules.patient.risk.RiskRuleConfig.SUGGESTION_LOW;
import static com.fitness.modules.patient.risk.RiskRuleConfig.SUGGESTION_MEDIUM;
import static com.fitness.modules.patient.risk.RiskRuleConfig.normalizeSeverity;
import static com.fitness.modules.patient.risk.RiskRuleConfig.severityRank;
import static com.fitness.modules.patient.risk.RiskRuleConfig.severityText;

/**
 * 模块4 纯函数风险规则引擎：不调用大模型、不访问数据库，便于单元测试与复现。
 * 规则只做记录分级提示，不给出确诊、处方或具体治疗方案。
 */
public final class RiskRules {

    private RiskRules() {
    }

    public static RiskDecision evaluate(RiskContext ctx) {
        RiskContext.DiscomfortData d = ctx == null ? null : ctx.getDiscomfort();
        RiskContext.ExerciseData e = ctx == null ? null : ctx.getExercise();
        List<RiskContext.DiscomfortData> history = ctx == null || ctx.getHistory() == null
                ? new ArrayList<>() : ctx.getHistory();

        List<RiskDecision.Reason> reasons = new ArrayList<>();

        // 1) 高风险症状信号：麻木、明显肿胀、无法负重、发热
        List<String> signals = detectHighRiskSignals(d);
        if (!signals.isEmpty()) {
            reasons.add(new RiskDecision.Reason(RULE_HIGH_SYMPTOM_SIGN, LEVEL_HIGH,
                    "记录到需要重点关注的症状信号：" + String.join("、", signals) + "。"));
        }

        // 2) 疼痛评分 >= 7（不适疼痛评分或训练后疼痛评分）
        List<String> painParts = new ArrayList<>();
        if (d != null && d.getPainScore() != null && d.getPainScore() >= HIGH_PAIN_SCORE) {
            painParts.add("本次不适疼痛评分为 " + d.getPainScore() + "/10（≥" + HIGH_PAIN_SCORE + "）");
        }
        if (e != null && e.getPainAfter() != null && e.getPainAfter() >= HIGH_PAIN_SCORE) {
            painParts.add("训练后疼痛评分为 " + e.getPainAfter() + "/10（≥" + HIGH_PAIN_SCORE + "）");
        }
        if (!painParts.isEmpty()) {
            reasons.add(new RiskDecision.Reason(RULE_HIGH_PAIN_SCORE, LEVEL_HIGH,
                    String.join("；", painParts) + "。"));
        }

        // 3) 重度不适
        if (d != null && SEVERITY_SEVERE.equals(normalizeSeverity(d.getSeverity()))) {
            reasons.add(new RiskDecision.Reason(RULE_HIGH_SEVERITY, LEVEL_HIGH, "本次不适程度记录为重度。"));
        }

        // 4) 训练后疼痛较训练前增加 >= 3：中风险；若训练后 >= 7 则升级为高风险
        if (e != null && e.getPainBefore() != null && e.getPainAfter() != null) {
            int diff = e.getPainAfter() - e.getPainBefore();
            if (diff >= PAIN_INCREASE_THRESHOLD) {
                String level = e.getPainAfter() >= HIGH_PAIN_SCORE ? LEVEL_HIGH : LEVEL_MEDIUM;
                reasons.add(new RiskDecision.Reason(RULE_PAIN_INCREASE, level,
                        "训练后疼痛评分较训练前增加 " + diff + " 分（" + e.getPainBefore() + "→"
                                + e.getPainAfter() + "，≥" + PAIN_INCREASE_THRESHOLD + " 分）。"));
            }
        }

        // 5) 连续 3 天中度及以上不适（含当前记录当天）
        checkConsecutiveDays(d, history, reasons);

        // 6) 同一部位 7 天内不适明显增加
        checkSamePartWorsening(d, history, reasons);

        String level = LEVEL_LOW;
        String primaryRule = RULE_LOW_RISK;
        String message = LOW_MESSAGE;
        if (!reasons.isEmpty()) {
            boolean hasHigh = reasons.stream().anyMatch(r -> LEVEL_HIGH.equals(r.getLevel()));
            boolean hasMedium = reasons.stream().anyMatch(r -> LEVEL_MEDIUM.equals(r.getLevel()));
            level = hasHigh ? LEVEL_HIGH : (hasMedium ? LEVEL_MEDIUM : LEVEL_LOW);
            for (RiskDecision.Reason r : reasons) {
                if (level.equals(r.getLevel())) {
                    primaryRule = r.getCode();
                    break;
                }
            }
            String joined = reasons.stream()
                    .map(r -> stripTrailingPunctuation(r.getText()))
                    .collect(Collectors.joining("；"));
            message = "根据记录规则：" + joined + "。";
        }
        String suggestion = LEVEL_HIGH.equals(level) ? SUGGESTION_HIGH
                : (LEVEL_MEDIUM.equals(level) ? SUGGESTION_MEDIUM : SUGGESTION_LOW);

        RiskDecision decision = new RiskDecision();
        decision.setRiskLevel(level);
        decision.setRuleCode(primaryRule);
        decision.setMessage(message);
        decision.setSuggestion(suggestion);
        decision.setReasons(reasons);
        return decision;
    }

    // ---------- 高风险症状信号 ----------

    private static List<String> detectHighRiskSignals(RiskContext.DiscomfortData d) {
        Set<String> signals = new LinkedHashSet<>();
        if (d == null) {
            return new ArrayList<>();
        }
        String symptom = trimToNull(d.getSymptomType());
        String desc = d.getDescription() == null ? "" : d.getDescription();
        int sevRank = severityRank(normalizeSeverity(d.getSeverity()));

        if ("numbness".equalsIgnoreCase(symptom)) {
            signals.add("麻木");
        }
        if ("swelling".equalsIgnoreCase(symptom) && sevRank >= 2) {
            signals.add("明显肿胀");
        }
        for (Map.Entry<String, List<String>> entry : HIGH_RISK_SYMPTOM_KEYWORDS.entrySet()) {
            for (String kw : entry.getValue()) {
                if (containsPositiveKeyword(desc, kw)) {
                    signals.add(entry.getKey());
                    break;
                }
            }
        }
        return new ArrayList<>(signals);
    }

    /** 关键词前出现否定词（如“无麻木”“没有明显肿胀”）时不视为命中 */
    static boolean containsPositiveKeyword(String text, String keyword) {
        if (text == null || keyword == null || keyword.isEmpty()) {
            return false;
        }
        int from = 0;
        while (from <= text.length() - keyword.length()) {
            int idx = text.indexOf(keyword, from);
            if (idx < 0) {
                return false;
            }
            String prefix = text.substring(Math.max(0, idx - 4), idx).trim();
            boolean negated = false;
            for (String neg : NEGATION_WORDS) {
                if (prefix.endsWith(neg)) {
                    negated = true;
                    break;
                }
            }
            if (!negated) {
                return true;
            }
            from = idx + keyword.length();
        }
        return false;
    }

    // ---------- 连续 3 天中度及以上不适 ----------

    private static void checkConsecutiveDays(RiskContext.DiscomfortData d,
                                             List<RiskContext.DiscomfortData> history,
                                             List<RiskDecision.Reason> reasons) {
        if (d == null || d.getOccurTime() == null) {
            return;
        }
        if (severityRank(normalizeSeverity(d.getSeverity())) < severityRank("moderate")) {
            return;
        }
        LocalDate curDate = d.getOccurTime().toLocalDate();
        LocalDate fromDate = curDate.minusDays(CONSECUTIVE_DAYS - 1L);
        Set<LocalDate> covered = new HashSet<>();
        covered.add(curDate);
        for (RiskContext.DiscomfortData h : history) {
            if (h == null || h.getOccurTime() == null) {
                continue;
            }
            if (d.getId() != null && d.getId().equals(h.getId())) {
                continue;
            }
            if (severityRank(normalizeSeverity(h.getSeverity())) < severityRank("moderate")) {
                continue;
            }
            LocalDate hd = h.getOccurTime().toLocalDate();
            if (!hd.isBefore(fromDate) && !hd.isAfter(curDate)) {
                covered.add(hd);
            }
        }
        boolean allCovered = true;
        for (int i = 0; i < CONSECUTIVE_DAYS; i++) {
            if (!covered.contains(curDate.minusDays(i))) {
                allCovered = false;
                break;
            }
        }
        if (allCovered) {
            reasons.add(new RiskDecision.Reason(RULE_CONSECUTIVE_DAYS, LEVEL_MEDIUM,
                    "已连续 " + CONSECUTIVE_DAYS + " 天（" + fromDate + " 至 " + curDate + "）记录到中度及以上不适。"));
        }
    }

    // ---------- 同一部位 7 天内不适明显增加 ----------

    private static void checkSamePartWorsening(RiskContext.DiscomfortData d,
                                               List<RiskContext.DiscomfortData> history,
                                               List<RiskDecision.Reason> reasons) {
        if (d == null || d.getOccurTime() == null) {
            return;
        }
        LocalDateTime curTime = d.getOccurTime();
        LocalDateTime windowStart = curTime.minusDays(SAME_PART_WINDOW_DAYS);
        RiskContext.DiscomfortData prev = null;
        for (RiskContext.DiscomfortData h : history) {
            if (h == null || h.getOccurTime() == null) {
                continue;
            }
            if (d.getId() != null && d.getId().equals(h.getId())) {
                continue;
            }
            if (!sameBodyPart(d, h)) {
                continue;
            }
            if (h.getOccurTime().isBefore(windowStart) || h.getOccurTime().isAfter(curTime)) {
                continue;
            }
            if (prev == null) {
                prev = h;
            } else {
                int cmp = h.getOccurTime().compareTo(prev.getOccurTime());
                if (cmp > 0 || (cmp == 0 && compareIds(h.getId(), prev.getId()) > 0)) {
                    prev = h;
                }
            }
        }
        if (prev == null) {
            return;
        }
        String curSev = normalizeSeverity(d.getSeverity());
        String prevSev = normalizeSeverity(prev.getSeverity());
        int curRank = severityRank(curSev);
        int prevRank = severityRank(prevSev);
        boolean painUp = d.getPainScore() != null && prev.getPainScore() != null
                && d.getPainScore() - prev.getPainScore() >= SAME_PART_PAIN_INCREASE;
        boolean severityUp = prevRank > 0 && curRank > prevRank
                && (d.getPainScore() == null || prev.getPainScore() == null
                || d.getPainScore() >= prev.getPainScore());
        if (!painUp && !severityUp) {
            return;
        }
        List<String> parts = new ArrayList<>();
        if (painUp) {
            parts.add("疼痛评分由 " + prev.getPainScore() + " 升至 " + d.getPainScore()
                    + "（增加 " + (d.getPainScore() - prev.getPainScore()) + " 分）");
        }
        if (severityUp) {
            parts.add("程度由" + severityText(prevSev) + "升至" + severityText(curSev));
        }
        reasons.add(new RiskDecision.Reason(RULE_SAME_PART_WORSENING, LEVEL_MEDIUM,
                "同一部位（" + partLabel(d) + "）" + SAME_PART_WINDOW_DAYS + " 天内不适较前次明显增加："
                        + String.join("；", parts) + "。"));
    }

    private static boolean sameBodyPart(RiskContext.DiscomfortData a, RiskContext.DiscomfortData b) {
        String ca = trimToNull(a.getBodyPartCode());
        String cb = trimToNull(b.getBodyPartCode());
        if (ca != null && cb != null) {
            if (!ca.equalsIgnoreCase(cb)) {
                return false;
            }
            if ("other".equalsIgnoreCase(ca)) {
                String ta = trimToNull(a.getBodyPartText());
                String tb = trimToNull(b.getBodyPartText());
                return ta != null && ta.equals(tb);
            }
            return true;
        }
        String ta = trimToNull(a.getBodyPartText());
        String tb = trimToNull(b.getBodyPartText());
        return ta != null && ta.equals(tb);
    }

    private static String partLabel(RiskContext.DiscomfortData d) {
        String text = trimToNull(d.getBodyPartText());
        if (text != null) {
            return text;
        }
        String code = trimToNull(d.getBodyPartCode());
        return code == null ? "未填写" : code;
    }

    private static int compareIds(Long a, Long b) {
        long x = a == null ? 0L : a;
        long y = b == null ? 0L : b;
        return Long.compare(x, y);
    }

    private static String stripTrailingPunctuation(String text) {
        if (text == null) {
            return "";
        }
        String v = text.trim();
        while (v.endsWith("。") || v.endsWith("；") || v.endsWith(".")) {
            v = v.substring(0, v.length() - 1).trim();
        }
        return v;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }
}
