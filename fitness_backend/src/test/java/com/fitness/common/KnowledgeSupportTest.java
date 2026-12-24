package com.fitness.common;

import com.fitness.entity.KnowledgeDoc;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 模块7 康复知识库公共规则单元测试（不依赖 Spring / 数据库）：
 * 处理状态枚举、标签规范化、搜索覆盖范围、患者可见性、档案相关推荐依据。
 */
class KnowledgeSupportTest {

    private static KnowledgeDoc doc(String title, String description, String content, String tags) {
        KnowledgeDoc d = new KnowledgeDoc();
        d.setId(1L);
        d.setTitle(title);
        d.setDescription(description);
        d.setContent(content);
        d.setTags(tags);
        d.setEnabled(1);
        d.setProcessStatus(KnowledgeSupport.STATUS_SUCCESS);
        d.setUpdatedAt(LocalDateTime.of(2026, 12, 24, 10, 0, 0));
        return d;
    }

    @Test
    void processStatusEnumIsUnified() {
        assertEquals(List.of("pending", "processing", "success", "failed"), KnowledgeSupport.PROCESS_STATUSES);
        assertTrue(KnowledgeSupport.isValidProcessStatus("pending"));
        assertTrue(KnowledgeSupport.isValidProcessStatus("processing"));
        assertTrue(KnowledgeSupport.isValidProcessStatus("success"));
        assertTrue(KnowledgeSupport.isValidProcessStatus("failed"));
        assertFalse(KnowledgeSupport.isValidProcessStatus("completed"));
        assertFalse(KnowledgeSupport.isValidProcessStatus(""));
        assertFalse(KnowledgeSupport.isValidProcessStatus(null));
        assertEquals("待处理", KnowledgeSupport.processStatusText("pending"));
        assertEquals("处理中", KnowledgeSupport.processStatusText("processing"));
        assertEquals("处理完成", KnowledgeSupport.processStatusText("success"));
        assertEquals("处理失败", KnowledgeSupport.processStatusText("failed"));
        assertEquals(4, KnowledgeSupport.processStatusOptions().size());
        Map<String, String> first = KnowledgeSupport.processStatusOptions().get(0);
        assertEquals("pending", first.get("code"));
    }

    @Test
    void readableRequiresEnabledSuccessAndNonBlankContent() {
        KnowledgeDoc ok = doc("标题", "描述", "正文", "标签");
        assertTrue(KnowledgeSupport.isReadable(ok));

        ok.setEnabled(0);
        assertFalse(KnowledgeSupport.isReadable(ok));
        ok.setEnabled(1);

        ok.setProcessStatus("pending");
        assertFalse(KnowledgeSupport.isReadable(ok));
        ok.setProcessStatus("processing");
        assertFalse(KnowledgeSupport.isReadable(ok));
        ok.setProcessStatus("failed");
        assertFalse(KnowledgeSupport.isReadable(ok));
        ok.setProcessStatus("completed");
        assertFalse(KnowledgeSupport.isReadable(ok));
        ok.setProcessStatus("success");

        ok.setContent("   ");
        assertFalse(KnowledgeSupport.isReadable(ok));
        ok.setContent(null);
        assertFalse(KnowledgeSupport.isReadable(ok));
    }

    @Test
    void searchCoversTitleDescriptionContentAndTags() {
        KnowledgeDoc d = doc("膝关节术后康复", "恢复期训练摘要", "本文正文介绍踝泵练习", "消肿,活动度");
        assertTrue(KnowledgeSupport.matchesKeyword(d, "膝关节"));
        assertTrue(KnowledgeSupport.matchesKeyword(d, "恢复期"));
        assertTrue(KnowledgeSupport.matchesKeyword(d, "踝泵"));
        assertTrue(KnowledgeSupport.matchesKeyword(d, "活动度"));
        assertTrue(KnowledgeSupport.matchesKeyword(d, "  消肿  "));
        assertFalse(KnowledgeSupport.matchesKeyword(d, "不存在的关键词"));
        assertTrue(KnowledgeSupport.matchesKeyword(d, ""));
        assertTrue(KnowledgeSupport.matchesKeyword(d, null));
    }

    @Test
    void tagsNormalizeDeduplicatesAndSplit() {
        assertEquals("膝关节,术后早期,消肿", KnowledgeSupport.normalizeTags(" 膝关节，术后早期, 膝关节；消肿 "));
        assertNull(KnowledgeSupport.normalizeTags(" ， , "));
        assertEquals(List.of("膝关节", "术后早期", "消肿"),
                KnowledgeSupport.splitTags("膝关节，术后早期、消肿"));
        assertTrue(KnowledgeSupport.splitTags(null).isEmpty());
    }

    @Test
    void recommendationMatchesPartStageAndInjuryTypeWithReasons() {
        KnowledgeDoc d = doc("前交叉韧带重建术后早期康复", "术后消肿与活动度", "正文", "膝关节,术后早期");
        d.setBodyPart("knee");
        d.setRehabStage("recovery");
        d.setInjuryType("前交叉韧带重建");

        KnowledgeSupport.Recommendation rec = KnowledgeSupport.recommend(
                d, "knee", "膝关节", "前交叉韧带重建术后", "recovery", "恢复期");
        assertTrue(rec.recommended());
        assertEquals(120, rec.score());
        assertEquals(3, rec.reasons().size());
        assertEquals("与您的膝关节、恢复期相关", rec.label());
        assertTrue(rec.reasonText().contains("适用部位相符（膝关节）"));
        assertTrue(rec.reasonText().contains("损伤类型相符（前交叉韧带重建）"));
        assertTrue(rec.reasonText().contains("康复阶段相符（恢复期）"));

        KnowledgeSupport.Recommendation unmatched = KnowledgeSupport.recommend(
                d, "ankle", "踝关节", "踝关节扭伤", "acute", "急性期");
        assertFalse(unmatched.recommended());
        assertEquals(0, unmatched.score());
        assertTrue(unmatched.reasons().isEmpty());
        assertEquals("", unmatched.label());
        assertEquals("", unmatched.reasonText());
    }

    @Test
    void recommendationTypeOnlyUsesInjuryTypeInLabel() {
        KnowledgeDoc d = doc("半月板损伤恢复", "描述", "正文", "半月板");
        d.setInjuryType("半月板损伤");
        KnowledgeSupport.Recommendation rec = KnowledgeSupport.recommend(
                d, "knee", "膝关节", "半月板损伤术后", null, null);
        assertTrue(rec.recommended());
        assertEquals(40, rec.score());
        assertEquals("与您的半月板损伤术后相关", rec.label());
        assertTrue(rec.reasonText().contains("损伤类型相符（半月板损伤）"));
    }
}
