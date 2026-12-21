package com.fitness.common;

import java.util.List;
import java.util.Map;

/**
 * 业务常量与展示文案
 */
public final class BizConstants {

    private BizConstants() {
    }

    public static final Map<String, String> STATUS_TEXT = Map.of(
            "pending", "待处理",
            "accepted", "已受理",
            "serving", "服务中",
            "completed", "已完成",
            "rejected", "已拒绝"
    );

    public static final Map<String, String> AUTH_TEXT = Map.of(
            "basic", "基本资料（含康复档案）",
            "exercise", "运动记录",
            "discomfort", "不适记录",
            "ai_summary", "AI阶段总结"
    );

    public static final Map<String, String> SEVERITY_TEXT = Map.of(
            "mild", "轻度",
            "moderate", "中度",
            "severe", "重度"
    );

    public static final Map<String, String> RISK_LEVEL_TEXT = Map.of(
            "low", "低风险",
            "medium", "中风险",
            "high", "高风险"
    );

    public static final Map<String, String> RISK_STATUS_TEXT = Map.of(
            "pending", "待处理",
            "help_requested", "已求助",
            "handled", "已处理",
            "no_action", "无需处理",
            "closed", "已关闭"
    );

    public static final Map<String, String> RISK_SOURCE_TEXT = Map.of(
            "exercise", "运动记录",
            "discomfort", "不适记录"
    );

    public static String riskLevelText(String level) {
        return RISK_LEVEL_TEXT.getOrDefault(level, level == null ? "" : level);
    }

    public static String riskStatusText(String status) {
        return RISK_STATUS_TEXT.getOrDefault(status, status == null ? "" : status);
    }

    public static String riskSourceText(String sourceType) {
        return RISK_SOURCE_TEXT.getOrDefault(sourceType, sourceType == null ? "" : sourceType);
    }

    public static String statusText(String status) {
        return STATUS_TEXT.getOrDefault(status, status == null ? "" : status);
    }

    public static String authText(String type) {
        return AUTH_TEXT.getOrDefault(type, type == null ? "" : type);
    }

    public static String joinAuthScope(List<String> types) {
        if (types == null || types.isEmpty()) {
            return "";
        }
        return types.stream().map(BizConstants::authText).reduce((a, b) -> a + "、" + b).orElse("");
    }
}
