package com.fitness.modules.patient.risk;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模块4 风险规则阈值与文案集中配置（不使用大模型，全部为确定性规则）。
 *
 * 阈值设定说明（仅用于记录分级提示，不构成医学诊断或治疗方案）：
 * 1. 疼痛评分 ≥ 7/10 或重度不适 -> 高风险：0-10 评分中 7 分及以上属于需要重点关注的疼痛水平，
 *    采用明确边界便于患者理解与复核；
 * 2. 训练后疼痛较训练前增加 ≥ 3 分 -> 中风险；若训练后同时 ≥ 7 分则由高风险规则覆盖并保留该原因，
 *    3 分阈值用于识别训练负荷后较明显的变化，尽量减少单次波动误报；
 * 3. 连续 3 天中度及以上不适 -> 中风险：持续多日未缓解提示需要专业评估；
 * 4. 同一部位 7 天内疼痛评分增加 ≥ 2 分，或程度等级上升且疼痛未下降 -> 中风险；
 * 5. 麻木、明显肿胀、无法负重、发热等症状信号 -> 高风险：需要尽快由专业人员评估，
 *    规则只做提示，不判断病因。
 */
public final class RiskRuleConfig {

    private RiskRuleConfig() {
    }

    public static final int PAIN_SCORE_MIN = 0;
    public static final int PAIN_SCORE_MAX = 10;

    /** 高风险疼痛评分阈值（含边界） */
    public static final int HIGH_PAIN_SCORE = 7;
    /** 重度不适编码 */
    public static final String SEVERITY_MILD = "mild";
    public static final String SEVERITY_MODERATE = "moderate";
    public static final String SEVERITY_SEVERE = "severe";

    /** 训练后较训练前疼痛增加阈值（含边界） */
    public static final int PAIN_INCREASE_THRESHOLD = 3;

    /** 连续不适天数阈值（含当前记录当天） */
    public static final int CONSECUTIVE_DAYS = 3;

    /** 同部位对比时间窗口（天） */
    public static final int SAME_PART_WINDOW_DAYS = 7;
    /** 同部位疼痛评分明显增加阈值（分） */
    public static final int SAME_PART_PAIN_INCREASE = 2;

    public static final String LEVEL_LOW = "low";
    public static final String LEVEL_MEDIUM = "medium";
    public static final String LEVEL_HIGH = "high";

    public static final String RULE_LOW_RISK = "LOW_RISK";
    public static final String RULE_HIGH_SYMPTOM_SIGN = "HIGH_SYMPTOM_SIGN";
    public static final String RULE_HIGH_PAIN_SCORE = "HIGH_PAIN_SCORE";
    public static final String RULE_HIGH_SEVERITY = "HIGH_SEVERITY";
    public static final String RULE_PAIN_INCREASE = "PAIN_INCREASE";
    public static final String RULE_CONSECUTIVE_DAYS = "CONSECUTIVE_DAYS";
    public static final String RULE_SAME_PART_WORSENING = "SAME_PART_WORSENING";

    /**
     * 高风险症状信号关键词（按展示标签分组，固定顺序）。
     * 描述中出现对应关键词（且前面没有“无/没有/未/不/否认”等否定词）时命中。
     */
    public static final Map<String, List<String>> HIGH_RISK_SYMPTOM_KEYWORDS;

    static {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("麻木", List.of("麻木"));
        m.put("明显肿胀", List.of("明显肿胀", "肿胀明显", "严重肿胀", "显著肿胀", "肿胀加重", "肿胀明显加重"));
        m.put("无法负重", List.of("无法负重", "不能负重", "无法站立", "不能站立", "无法行走", "不能走路",
                "不敢着地", "不能着地", "无法踩地", "不能踩地"));
        m.put("发热", List.of("发热", "发烧", "高热", "体温升高"));
        HIGH_RISK_SYMPTOM_KEYWORDS = Collections.unmodifiableMap(m);
    }

    /** 否定词：出现关键词前时视为阴性描述，不触发高风险症状规则 */
    public static final List<String> NEGATION_WORDS = List.of("无明显", "未见", "未诉", "未出现", "否认", "没有",
            "不伴有", "不伴", "无", "未", "不", "非");

    public static final String LOW_MESSAGE = "根据记录规则：本次记录未触发风险规则，暂未发现需要特别提示的异常。";
    public static final String SUGGESTION_LOW = "请继续保持规律记录，按康复计划进行训练；如出现新的不适或症状加重，请及时记录并联系康复师。";
    public static final String SUGGESTION_MEDIUM = "建议适当降低训练强度或暂停当前动作并观察变化，可向康复师发起求助；如症状持续或加重，请及时就医。";
    public static final String SUGGESTION_HIGH = "建议立即暂停训练，尽快联系您的康复师；如症状持续或加重，请及时就医。";

    public static int severityRank(String severity) {
        if (severity == null) {
            return 0;
        }
        switch (severity.trim().toLowerCase()) {
            case SEVERITY_MILD:
                return 1;
            case SEVERITY_MODERATE:
                return 2;
            case SEVERITY_SEVERE:
                return 3;
            default:
                return 0;
        }
    }

    public static String severityText(String severity) {
        switch (severityRank(severity)) {
            case 1:
                return "轻度";
            case 2:
                return "中度";
            case 3:
                return "重度";
            default:
                return "未填写";
        }
    }

    /** 兼容旧中文程度写法，统一为 mild/moderate/severe */
    public static String normalizeSeverity(String severity) {
        if (severity == null) {
            return null;
        }
        String v = severity.trim();
        switch (v) {
            case "轻":
            case "轻度":
                return SEVERITY_MILD;
            case "中":
            case "中度":
                return SEVERITY_MODERATE;
            case "重":
            case "重度":
                return SEVERITY_SEVERE;
            default:
                return v.toLowerCase();
        }
    }
}
