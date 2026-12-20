package com.fitness.modules.patient.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.Dict;
import com.fitness.entity.DiscomfortRecord;
import com.fitness.entity.ExerciseRecord;
import com.fitness.mapper.DictMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 康复记录公共规则：字典编码校验、旧中文值映射、中文文案与下拉选项。
 * 患者端记录页与康复师授权数据、阶段总结共用同一套字典口径。
 */
@Component
@RequiredArgsConstructor
public class RehabRecordSupport {

    /** 身体部位统一复用模块2的 injury_part 字典，避免两套部位编码 */
    public static final String DICT_BODY_PART = RehabProfileSupport.DICT_INJURY_PART;
    public static final String DICT_EXERCISE = "exercise_item";
    public static final String DICT_INTENSITY = "intensity";
    public static final String DICT_COMPLETION = "completion_status";
    public static final String DICT_SEVERITY = "severity";
    public static final String DICT_SYMPTOM = "symptom_type";
    public static final String DICT_TRIGGER = "trigger_scene";

    private final DictMapper dictMapper;
    private final RehabProfileSupport profileSupport;

    /** 记录表单用到的全部下拉/快捷选项（英文编码 + 中文名称） */
    public Map<String, Object> options() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("exerciseOptions", profileSupport.optionList(DICT_EXERCISE));
        m.put("intensityOptions", profileSupport.optionList(DICT_INTENSITY));
        m.put("completionStatusOptions", profileSupport.optionList(DICT_COMPLETION));
        m.put("bodyPartOptions", profileSupport.optionList(DICT_BODY_PART));
        m.put("symptomTypeOptions", profileSupport.optionList(DICT_SYMPTOM));
        m.put("severityOptions", profileSupport.optionList(DICT_SEVERITY));
        m.put("triggerSceneOptions", profileSupport.optionList(DICT_TRIGGER));
        return m;
    }

    /** 解析启用的字典项：支持传英文编码或中文名称，返回规范编码 */
    public String resolveCode(String dictType, String raw, String emptyMessage, String invalidMessage) {
        String v = trimToNull(raw);
        if (v == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), emptyMessage);
        }
        Dict dict = findEnabledDict(dictType, v);
        if (dict == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), invalidMessage);
        }
        return dict.getDictCode();
    }

    /** 按中文名称查启用字典编码，找不到返回 null */
    public String findCodeByName(String dictType, String name) {
        String v = trimToNull(name);
        if (v == null) {
            return null;
        }
        Dict dict = dictMapper.selectOne(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, dictType)
                .eq(Dict::getEnabled, 1)
                .eq(Dict::getDictName, v)
                .last("LIMIT 1"));
        return dict == null ? null : dict.getDictCode();
    }

    /** 旧强度写法归一：低/低强度 -> low；中/中等/中等强度 -> medium；高/高强度 -> high */
    public String normalizeIntensityValue(String raw) {
        String v = trimToNull(raw);
        if (v == null) {
            return null;
        }
        switch (v) {
            case "低":
            case "低强度":
                return "low";
            case "中":
            case "中强度":
            case "中等":
            case "中等强度":
                return "medium";
            case "高":
            case "高强度":
                return "high";
            default:
                return v;
        }
    }

    public String resolveIntensity(String raw) {
        return resolveCode(DICT_INTENSITY, normalizeIntensityValue(raw),
                "请选择运动强度", "运动强度不在可选范围内，请重新选择");
    }

    /** 任意字典值显示为中文；未匹配时原样回退，避免前端直接显示裸英文编码 */
    public String textOf(String dictType, String raw) {
        String v = trimToNull(raw);
        if (v == null) {
            return null;
        }
        if (DICT_INTENSITY.equals(dictType)) {
            v = normalizeIntensityValue(v);
        }
        Dict dict = findEnabledDict(dictType, v);
        if (dict != null) {
            return dict.getDictName();
        }
        Dict byName = dictMapper.selectOne(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, dictType)
                .eq(Dict::getDictName, v)
                .last("LIMIT 1"));
        return byName == null ? v : byName.getDictName();
    }

    /** 运动项目中文显示：优先保留 exercise_type（旧数据/“其他”补充说明），为空时取字典名称 */
    public String exerciseDisplay(ExerciseRecord record) {
        if (record == null) {
            return null;
        }
        String type = trimToNull(record.getExerciseType());
        if (type != null) {
            return type;
        }
        String name = textOf(DICT_EXERCISE, record.getExerciseCode());
        return name == null ? "运动" : name;
    }

    /** 不适部位中文显示：优先保留 body_part（旧数据/“其他”补充说明），为空时取字典名称 */
    public String bodyPartDisplay(DiscomfortRecord record) {
        if (record == null) {
            return null;
        }
        String part = trimToNull(record.getBodyPart());
        if (part != null) {
            return part;
        }
        String name = textOf(DICT_BODY_PART, record.getBodyPartCode());
        return name == null ? "不适部位" : name;
    }

    /** 旧数据/旧接口兼容：根据中文部位文本推断编码，如“右膝外侧” -> knee；无法识别归入 other */
    public String inferBodyPartCode(String text) {
        String v = trimToNull(text);
        if (v == null) {
            return null;
        }
        String byName = findCodeByName(DICT_BODY_PART, v);
        if (byName != null) {
            return byName;
        }
        String trimmed = v.endsWith("部位") ? v.substring(0, v.length() - 2) : v;
        String byShortName = findCodeByName(DICT_BODY_PART, trimmed);
        if (byShortName != null) {
            return byShortName;
        }
        if (v.contains("膝") || v.contains("髌")) {
            return "knee";
        }
        if (v.contains("踝")) {
            return "ankle";
        }
        if (v.contains("肩")) {
            return "shoulder";
        }
        if (v.contains("腰") || v.contains("背")) {
            return "lumbar";
        }
        if (v.contains("颈")) {
            return "cervical";
        }
        if (v.contains("肘")) {
            return "elbow";
        }
        if (v.contains("髋")) {
            return "hip";
        }
        return "other";
    }

    private Dict findEnabledDict(String dictType, String raw) {
        String v = trimToNull(raw);
        if (v == null) {
            return null;
        }
        return dictMapper.selectOne(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, dictType)
                .eq(Dict::getEnabled, 1)
                .and(w -> w.eq(Dict::getDictCode, v).or().eq(Dict::getDictName, v))
                .orderByAsc(Dict::getId)
                .last("LIMIT 1"));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }
}
