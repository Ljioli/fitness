package com.fitness.modules.patient.risk;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 风险规则评估结果（可解释：包含命中的规则编码及原因文本）。
 */
@Data
public class RiskDecision {
    /** low / medium / high */
    private String riskLevel;
    /** 主规则编码（最高风险等级中首个命中的规则；无异常时为 LOW_RISK） */
    private String ruleCode;
    /** 面向患者的风险提示文案（规则原因，不构成医学诊断） */
    private String message;
    /** 下一步建议 */
    private String suggestion;
    /** 全部命中原因（含规则编码、等级与说明） */
    private List<Reason> reasons = new ArrayList<>();

    public boolean isHigh() {
        return "high".equals(riskLevel);
    }

    public boolean isMedium() {
        return "medium".equals(riskLevel);
    }

    public boolean isLow() {
        return "low".equals(riskLevel);
    }

    public boolean hasReason(String code) {
        return reasons != null && reasons.stream().anyMatch(r -> code.equals(r.getCode()));
    }

    @Data
    @AllArgsConstructor
    public static class Reason {
        private String code;
        private String level;
        private String text;
    }
}
