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
