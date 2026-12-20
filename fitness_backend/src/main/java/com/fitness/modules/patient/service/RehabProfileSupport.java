package com.fitness.modules.patient.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.Dict;
import com.fitness.entity.Patient;
import com.fitness.mapper.DictMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 患者当前康复档案的公共规则：字典校验、完整度计算、康复周数与摘要。
 * 患者端、康复师端共用同一套计算逻辑，避免前后端口径不一致。
 */
@Component
@RequiredArgsConstructor
public class RehabProfileSupport {

    public static final String DICT_INJURY_PART = "injury_part";
    public static final String DICT_REHAB_STAGE = "rehab_stage";

    /** 核心必填项数量：受伤部位、损伤类型、康复阶段 */
    public static final int CORE_TOTAL = 3;
    /** 补充完善项数量：受伤日期、手术日期、康复目标、禁忌事项、当前症状、过敏史 */
    public static final int OPTIONAL_TOTAL = 6;

    private final DictMapper dictMapper;

    /** 查询某类字典的启用选项（按 sort、id 排序） */
    public List<Dict> enabledOptions(String dictType) {
        return dictMapper.selectList(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, dictType)
                .eq(Dict::getEnabled, 1)
                .orderByAsc(Dict::getSort)
                .orderByAsc(Dict::getId));
    }

    /** 字典选项（前端下拉使用，存英文编码，显示中文名称） */
    public List<Map<String, String>> optionList(String dictType) {
        List<Map<String, String>> list = new ArrayList<>();
        for (Dict d : enabledOptions(dictType)) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("code", d.getDictCode());
            item.put("name", d.getDictName());
            list.add(item);
        }
        return list;
    }

    /** 根据编码取字典中文名称；编码为空返回 null，未匹配时回退显示原编码 */
    public String dictName(String dictType, String code) {
        String value = trimToNull(code);
        if (value == null) {
            return null;
        }
        Dict d = dictMapper.selectOne(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, dictType)
                .eq(Dict::getDictCode, value)
                .last("LIMIT 1"));
        return d == null ? value : d.getDictName();
    }

    /** 校验字典编码必填、存在且启用，返回规范化后的编码 */
    public String requireValidCode(String dictType, String rawCode, String emptyMessage, String invalidMessage) {
        String code = trimToNull(rawCode);
        if (code == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), emptyMessage);
        }
        Long count = dictMapper.selectCount(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, dictType)
                .eq(Dict::getDictCode, code)
                .eq(Dict::getEnabled, 1));
        if (count == null || count == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), invalidMessage);
        }
        return code;
    }

    /** 核心三项齐全即视为档案已完善 */
    public boolean isCoreComplete(Patient p) {
        return p != null
                && trimToNull(p.getInjuryPart()) != null
                && trimToNull(p.getInjuryType()) != null
                && trimToNull(p.getRehabStage()) != null;
    }

    /** 康复起算日期：有手术日期按手术日期，否则按受伤日期；都没有则为 null */
    public LocalDate rehabStartDate(Patient p) {
        if (p == null) {
            return null;
        }
        if (p.getSurgeryDate() != null) {
            return p.getSurgeryDate();
        }
        return p.getInjuryDate();
    }

    /** 康复第几周：起算日当天为第1周，每满7天加1周；无日期或日期晚于今天返回 null */
    public Integer rehabWeek(Patient p) {
        LocalDate start = rehabStartDate(p);
        if (start == null) {
            return null;
        }
        long days = ChronoUnit.DAYS.between(start, LocalDate.now());
        if (days < 0) {
            return null;
        }
        long week = days / 7 + 1;
        return week > Integer.MAX_VALUE ? null : (int) week;
    }

    public String rehabWeekText(Patient p) {
        Integer week = rehabWeek(p);
        return week == null ? null : "康复第" + week + "周";
    }

    /** 当前康复档案摘要：膝关节 · 前交叉韧带重建术后 · 恢复期；无任何核心信息返回 null */
    public String rehabSummary(Patient p) {
        if (p == null) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        String partName = dictName(DICT_INJURY_PART, p.getInjuryPart());
        if (partName != null) {
            parts.add(partName);
        }
        String type = trimToNull(p.getInjuryType());
        if (type != null) {
            parts.add(type);
        }
        String stageName = dictName(DICT_REHAB_STAGE, p.getRehabStage());
        if (stageName != null) {
            parts.add(stageName);
        }
        return parts.isEmpty() ? null : String.join(" · ", parts);
    }

    /**
     * 顶部用户信息展示文案：
     * 有日期+阶段：康复第N周 · 恢复期；仅有日期：康复第N周；仅有阶段：恢复期；否则提示完善档案。
     */
    public String rehabStatusText(Patient p) {
        String weekText = rehabWeekText(p);
        String stageName = dictName(DICT_REHAB_STAGE, p == null ? null : p.getRehabStage());
        if (weekText != null && stageName != null) {
            return weekText + " · " + stageName;
        }
        if (weekText != null) {
            return weekText;
        }
        if (stageName != null) {
            return stageName;
        }
        return "请完善康复档案";
    }

    /**
     * 档案完整度规则（固定）：
     * 共 9 项等权计算百分比 = round(已填项 / 9 * 100)；
     * 核心必填 3 项：受伤部位、损伤类型、康复阶段；
     * 补充完善 6 项：受伤日期、手术日期、康复目标、禁忌事项、当前症状、过敏史；
     * completed 仅当核心 3 项全部填写时为 true。
     */
    public Map<String, Object> completeness(Patient raw) {
        Patient p = raw == null ? new Patient() : raw;
        int coreFilled = 0;
        List<String> missingCore = new ArrayList<>();
        if (trimToNull(p.getInjuryPart()) != null) {
            coreFilled++;
        } else {
            missingCore.add("受伤部位");
        }
        if (trimToNull(p.getInjuryType()) != null) {
            coreFilled++;
        } else {
            missingCore.add("损伤类型");
        }
        if (trimToNull(p.getRehabStage()) != null) {
            coreFilled++;
        } else {
            missingCore.add("康复阶段");
        }

        int optionalFilled = 0;
        if (p.getInjuryDate() != null) {
            optionalFilled++;
        }
        if (p.getSurgeryDate() != null) {
            optionalFilled++;
        }
        if (trimToNull(p.getRehabGoal()) != null) {
            optionalFilled++;
        }
        if (trimToNull(p.getContraindications()) != null) {
            optionalFilled++;
        }
        if (trimToNull(p.getCurrentSymptoms()) != null) {
            optionalFilled++;
        }
        if (trimToNull(p.getAllergyHistory()) != null) {
            optionalFilled++;
        }

        int totalFilled = coreFilled + optionalFilled;
        int totalCount = CORE_TOTAL + OPTIONAL_TOTAL;
        int percent = (int) Math.round(totalFilled * 100.0 / totalCount);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("completed", coreFilled == CORE_TOTAL);
        m.put("percent", percent);
        m.put("coreFilled", coreFilled);
        m.put("coreTotal", CORE_TOTAL);
        m.put("optionalFilled", optionalFilled);
        m.put("optionalTotal", OPTIONAL_TOTAL);
        m.put("totalFilled", totalFilled);
        m.put("totalCount", totalCount);
        m.put("missingCore", missingCore);
        return m;
    }

    /** 康复档案全部返回字段（患者端个人中心、康复师授权数据共用） */
    public Map<String, Object> rehabFields(Patient p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("injuryPart", p.getInjuryPart());
        m.put("injuryPartText", dictName(DICT_INJURY_PART, p.getInjuryPart()));
        m.put("injuryType", p.getInjuryType());
        m.put("injuryDate", p.getInjuryDate());
        m.put("surgeryDate", p.getSurgeryDate());
        m.put("rehabStage", p.getRehabStage());
        m.put("rehabStageText", dictName(DICT_REHAB_STAGE, p.getRehabStage()));
        m.put("rehabGoal", p.getRehabGoal());
        m.put("contraindications", p.getContraindications());
        m.put("currentSymptoms", p.getCurrentSymptoms());
        m.put("allergyHistory", p.getAllergyHistory());
        m.put("profileCompleted", isCoreComplete(p));
        m.put("completeness", completeness(p));
        m.put("rehabStartDate", rehabStartDate(p));
        m.put("rehabWeek", rehabWeek(p));
        m.put("rehabWeekText", rehabWeekText(p));
        m.put("rehabStatusText", rehabStatusText(p));
        m.put("rehabSummary", rehabSummary(p));
        return m;
    }

    /** 下拉选项 */
    public Map<String, Object> rehabOptions() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("injuryPartOptions", optionList(DICT_INJURY_PART));
        m.put("rehabStageOptions", optionList(DICT_REHAB_STAGE));
        return m;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }
}
