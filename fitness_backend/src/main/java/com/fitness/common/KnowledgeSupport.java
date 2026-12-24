package com.fitness.common;

import com.fitness.entity.KnowledgeDoc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 模块7 康复知识库公共规则：
 * - 统一处理状态枚举：pending / processing / success / failed；
 * - 标签规范化与拆分；
 * - 关键词搜索（标题、描述、正文、标签，兼容损伤类型与来源）；
 * - 患者端“已启用且可阅读”的可见性判断；
 * - 基于康复档案的相关推荐与推荐依据。
 */
public final class KnowledgeSupport {

    private KnowledgeSupport() {
    }

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_PROCESSING = "processing";
    public static final String STATUS_SUCCESS = "success";
    public static final String STATUS_FAILED = "failed";

    public static final List<String> PROCESS_STATUSES = List.of(
            STATUS_PENDING, STATUS_PROCESSING, STATUS_SUCCESS, STATUS_FAILED);

    public static final Map<String, String> PROCESS_STATUS_TEXT;

    static {
        Map<String, String> map = new LinkedHashMap<>();
        map.put(STATUS_PENDING, "待处理");
        map.put(STATUS_PROCESSING, "处理中");
        map.put(STATUS_SUCCESS, "处理完成");
        map.put(STATUS_FAILED, "处理失败");
        PROCESS_STATUS_TEXT = Collections.unmodifiableMap(map);
    }

    public static boolean isValidProcessStatus(String status) {
        return status != null && PROCESS_STATUSES.contains(status);
    }

    public static String processStatusText(String status) {
        return PROCESS_STATUS_TEXT.getOrDefault(status, status == null ? "" : status);
    }

    public static List<Map<String, String>> processStatusOptions() {
        List<Map<String, String>> list = new ArrayList<>();
        for (String status : PROCESS_STATUSES) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("code", status);
            item.put("name", processStatusText(status));
            list.add(item);
        }
        return list;
    }

    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }

    /** 标签统一为英文逗号分隔、去重且保持输入顺序；无有效标签返回 null */
    public static String normalizeTags(String raw) {
        List<String> list = splitTags(raw);
        return list.isEmpty() ? null : String.join(",", list);
    }

    /** 将逗号/顿号/分号分隔的标签拆分为列表 */
    public static List<String> splitTags(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String part : raw.split("[,，、;；]+")) {
            String tag = part.trim();
            if (!tag.isEmpty()) {
                set.add(tag);
            }
        }
        return new ArrayList<>(set);
    }

    /** 患者端可见/可阅读：已启用 + 处理完成 + 正文非空 */
    public static boolean isReadable(KnowledgeDoc doc) {
        return doc != null
                && Integer.valueOf(1).equals(doc.getEnabled())
                && STATUS_SUCCESS.equals(doc.getProcessStatus())
                && trimToNull(doc.getContent()) != null;
    }

    /** 关键词搜索至少覆盖标题、描述、正文和标签 */
    public static boolean matchesKeyword(KnowledgeDoc doc, String keyword) {
        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        if (kw.isEmpty()) {
            return true;
        }
        if (doc == null) {
            return false;
        }
        String haystack = String.join(" ",
                nullToEmpty(doc.getTitle()),
                nullToEmpty(doc.getDescription()),
                nullToEmpty(doc.getContent()),
                nullToEmpty(doc.getTags()),
                nullToEmpty(doc.getInjuryType()),
                nullToEmpty(doc.getSource()))
                .toLowerCase(Locale.ROOT);
        return haystack.contains(kw);
    }

    /**
     * 基于患者康复档案计算单篇文档的相关推荐与推荐依据。
     * 匹配维度：适用部位、损伤类型、康复阶段。
     */
    public static Recommendation recommend(KnowledgeDoc doc, String injuryPart, String injuryPartName,
                                           String injuryType, String rehabStage, String rehabStageName) {
        if (doc == null) {
            return new Recommendation(false, 0, List.of(), "", "");
        }
        String docPart = trimToNull(doc.getBodyPart());
        String patientPart = trimToNull(injuryPart);
        boolean partMatch = docPart != null && docPart.equals(patientPart);

        boolean typeMatch = textOverlap(doc.getInjuryType(), injuryType);

        String docStage = trimToNull(doc.getRehabStage());
        String patientStage = trimToNull(rehabStage);
        boolean stageMatch = docStage != null && docStage.equals(patientStage);

        int score = 0;
        List<String> reasons = new ArrayList<>();
        if (partMatch) {
            score += 50;
            reasons.add("适用部位相符（" + firstNonBlank(injuryPartName, docPart) + "）");
        }
        if (typeMatch) {
            score += 40;
            reasons.add("损伤类型相符（" + firstNonBlank(trimToNull(doc.getInjuryType()), trimToNull(injuryType)) + "）");
        }
        if (stageMatch) {
            score += 30;
            reasons.add("康复阶段相符（" + firstNonBlank(rehabStageName, docStage) + "）");
        }

        boolean recommended = score > 0;
        if (!recommended) {
            return new Recommendation(false, 0, List.of(), "", "");
        }

        List<String> labelParts = new ArrayList<>();
        if (partMatch) {
            labelParts.add(firstNonBlank(injuryPartName, docPart));
        }
        if (stageMatch) {
            labelParts.add(firstNonBlank(rehabStageName, docStage));
        }
        if (labelParts.isEmpty() && typeMatch) {
            labelParts.add(firstNonBlank(trimToNull(injuryType), trimToNull(doc.getInjuryType())));
        }
        String label = "与您的" + String.join("、", labelParts) + "相关";
        String reasonText = "与您的康复档案相关：" + String.join("；", reasons);
        return new Recommendation(true, score, List.copyOf(reasons), label, reasonText);
    }

    private static boolean textOverlap(String a, String b) {
        String x = normalizeForCompare(a);
        String y = normalizeForCompare(b);
        if (x.length() < 2 || y.length() < 2) {
            return false;
        }
        return x.contains(y) || y.contains(x);
    }

    private static String normalizeForCompare(String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private static String firstNonBlank(String first, String second) {
        String a = trimToNull(first);
        return a != null ? a : nullToEmpty(trimToNull(second));
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** 推荐结果：是否推荐、匹配分、依据列表、精简标签、完整说明 */
    public record Recommendation(boolean recommended, int score, List<String> reasons,
                                 String label, String reasonText) {
    }
}
