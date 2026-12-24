package com.fitness.modules.patient.controller;

import com.fitness.common.Result;
import com.fitness.modules.patient.dto.CheckinRequest;
import com.fitness.modules.patient.dto.CreateRequestRequest;
import com.fitness.modules.patient.dto.DiscomfortRequest;
import com.fitness.modules.patient.dto.ExerciseRequest;
import com.fitness.modules.patient.dto.GenerateSummaryRequest;
import com.fitness.modules.patient.dto.ProfileUpdateRequest;
import com.fitness.modules.patient.dto.RehabProfileRequest;
import com.fitness.modules.patient.dto.UpdateAuthorizationsRequest;
import com.fitness.modules.patient.service.PatientService;
import com.fitness.modules.patient.service.RehabRecordService;
import com.fitness.modules.patient.service.RiskService;
import com.fitness.security.JwtUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 患者端接口（仅 patient 角色可访问）
 */
@RestController
@RequestMapping("/api/patient")
@RequiredArgsConstructor
public class PatientController {

    private final PatientService patientService;
    private final RehabRecordService rehabRecordService;
    private final RiskService riskService;
    private final JwtUtil jwtUtil;

    @GetMapping("/home")
    public Result<Map<String, Object>> home() {
        return Result.ok(patientService.home(jwtUtil.getCurrentUserId()));
    }

    // ---------- 个人资料 ----------
    @GetMapping("/profile")
    public Result<Map<String, Object>> profile() {
        return Result.ok(patientService.profile(jwtUtil.getCurrentUserId()));
    }

    @PutMapping("/profile")
    public Result<Map<String, Object>> updateProfile(@Valid @RequestBody ProfileUpdateRequest request) {
        return Result.ok(patientService.updateProfile(jwtUtil.getCurrentUserId(), request), "个人信息已保存");
    }

    /** 保存当前康复档案（受伤部位、损伤类型、康复阶段等） */
    @PutMapping("/profile/rehab")
    public Result<Map<String, Object>> updateRehabProfile(@Valid @RequestBody RehabProfileRequest request) {
        return Result.ok(patientService.updateRehabProfile(jwtUtil.getCurrentUserId(), request), "康复档案已保存");
    }

    // ---------- 康复师 ----------
    @GetMapping("/therapists")
    public Result<List<Map<String, Object>>> therapists(@RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) String specialty) {
        return Result.ok(patientService.therapists(keyword, specialty));
    }

    @GetMapping("/therapists/specialties")
    public Result<List<String>> specialties() {
        return Result.ok(patientService.specialties());
    }

    @GetMapping("/therapists/{id}")
    public Result<Map<String, Object>> therapistDetail(@PathVariable Long id) {
        return Result.ok(patientService.therapistDetail(id));
    }

    // ---------- 求助申请（模块6：求助详情为患者唯一主入口） ----------
    /** 我的求助列表：默认隐藏已撤回申请；includeWithdrawn=true 时可查看撤回记录用于审计回顾 */
    @GetMapping("/requests")
    public Result<List<Map<String, Object>>> requests(
            @RequestParam(required = false, defaultValue = "false") Boolean includeWithdrawn) {
        return Result.ok(patientService.requests(jwtUtil.getCurrentUserId(), includeWithdrawn));
    }

    @PostMapping("/requests")
    public Result<Map<String, Object>> createRequest(@Valid @RequestBody CreateRequestRequest request) {
        return Result.ok(patientService.createRequest(jwtUtil.getCurrentUserId(), request), "求助申请已提交，请等待康复师受理");
    }

    /** 求助详情：患者唯一主入口（状态进度、描述、档案摘要、授权范围、关联风险/记录/总结、指导版本与处理结果） */
    @GetMapping("/requests/{id}")
    public Result<Map<String, Object>> requestDetail(@PathVariable Long id) {
        return Result.ok(patientService.requestDetail(jwtUtil.getCurrentUserId(), id));
    }

    /** 调整可选授权（exercise/discomfort/ai_summary）：撤销写入 revoked_at 保留审计，不物理删除 */
    @PutMapping("/requests/{id}/authorizations")
    public Result<Map<String, Object>> updateAuthorizations(@PathVariable Long id,
                                                            @RequestBody(required = false) UpdateAuthorizationsRequest request) {
        List<String> types = request == null ? null : request.getAuthTypes();
        return Result.ok(patientService.updateAuthorizations(jwtUtil.getCurrentUserId(), id, types), "授权范围已更新");
    }

    @DeleteMapping("/requests/{id}")
    public Result<Map<String, Object>> withdrawRequest(@PathVariable Long id) {
        return Result.ok(patientService.withdrawRequest(jwtUtil.getCurrentUserId(), id), "申请已撤回");
    }

    // ---------- 风险提示（模块4） ----------
    /** 当前未处理的中高风险预警（待处理 + 已求助；高风险优先，再按提交时间倒序） */
    @GetMapping("/risk-alerts")
    public Result<List<Map<String, Object>>> riskAlerts() {
        return Result.ok(riskService.patientActiveAlerts(jwtUtil.getCurrentUserId()));
    }

    /** 一键求助草稿：自动带入风险原因、建议、关联记录与最近记录，返回可选康复师 */
    @GetMapping("/risk-alerts/{id}/help-draft")
    public Result<Map<String, Object>> riskHelpDraft(@PathVariable Long id) {
        return Result.ok(riskService.patientHelpDraft(jwtUtil.getCurrentUserId(), id));
    }

    // ---------- 康复记录 ----------
    /** 康复记录表单选项：运动项目、强度、完成情况、身体部位、症状类型、严重程度、触发场景 */
    @GetMapping("/records/options")
    public Result<Map<String, Object>> recordOptions() {
        return Result.ok(rehabRecordService.options());
    }

    /**
     * 康复记录台账：支持日期范围、类型、部位筛选与分页。
     * 返回 records 为统一时间线；exercise/discomfort 为当前页分类子集（兼容首页读取）。
     */
    @GetMapping("/records")
    public Result<Map<String, Object>> records(@RequestParam(required = false) String startDate,
                                               @RequestParam(required = false) String endDate,
                                               @RequestParam(required = false) String type,
                                               @RequestParam(required = false) String bodyPart,
                                               @RequestParam(required = false) Integer page,
                                               @RequestParam(required = false) Integer size) {
        return Result.ok(rehabRecordService.records(jwtUtil.getCurrentUserId(),
                startDate, endDate, type, bodyPart, page, size));
    }

    /** 今日打卡：一次提交运动与可选不适（同一事务） */
    @PostMapping("/records/checkin")
    public Result<Map<String, Object>> checkin(@Valid @RequestBody CheckinRequest request) {
        return Result.ok(rehabRecordService.createCheckin(jwtUtil.getCurrentUserId(), request), "打卡记录已保存");
    }

    /** 单独新增运动记录（保留旧入口，兼容旧调用） */
    @PostMapping("/records/exercise")
    public Result<Map<String, Object>> addExercise(@Valid @RequestBody ExerciseRequest request) {
        return Result.ok(rehabRecordService.addExercise(jwtUtil.getCurrentUserId(), request), "运动记录已提交");
    }

    /** 单独新增不适记录（保留入口，可记录非运动场景的不适） */
    @PostMapping("/records/discomfort")
    public Result<Map<String, Object>> addDiscomfort(@Valid @RequestBody DiscomfortRequest request) {
        return Result.ok(rehabRecordService.addDiscomfort(jwtUtil.getCurrentUserId(), request), "不适记录已提交");
    }

    @PutMapping("/records/exercise/{id}")
    public Result<Map<String, Object>> updateExercise(@PathVariable Long id,
                                                      @Valid @RequestBody ExerciseRequest request) {
        return Result.ok(rehabRecordService.updateExercise(jwtUtil.getCurrentUserId(), id, request), "运动记录已更新");
    }

    @PutMapping("/records/discomfort/{id}")
    public Result<Map<String, Object>> updateDiscomfort(@PathVariable Long id,
                                                        @Valid @RequestBody DiscomfortRequest request) {
        return Result.ok(rehabRecordService.updateDiscomfort(jwtUtil.getCurrentUserId(), id, request), "不适记录已更新");
    }

    @DeleteMapping("/records/exercise/{id}")
    public Result<Void> deleteExercise(@PathVariable Long id) {
        rehabRecordService.deleteExercise(jwtUtil.getCurrentUserId(), id);
        return Result.ok(null, "运动记录已删除");
    }

    @DeleteMapping("/records/discomfort/{id}")
    public Result<Void> deleteDiscomfort(@PathVariable Long id) {
        rehabRecordService.deleteDiscomfort(jwtUtil.getCurrentUserId(), id);
        return Result.ok(null, "不适记录已删除");
    }

    // ---------- 阶段总结 ----------
    @GetMapping("/summaries")
    public Result<List<Map<String, Object>>> summaries(@RequestParam(required = false) Integer periodDays) {
        return Result.ok(patientService.summaries(jwtUtil.getCurrentUserId(), periodDays));
    }

    @GetMapping("/summaries/{id}")
    public Result<Map<String, Object>> summaryDetail(@PathVariable Long id) {
        return Result.ok(patientService.summaryDetail(jwtUtil.getCurrentUserId(), id));
    }

    @PostMapping("/summaries/generate")
    public Result<Map<String, Object>> generateSummary(@RequestParam(required = false) Integer periodDays,
                                                       @RequestBody(required = false) GenerateSummaryRequest body) {
        Integer days = body != null && body.getPeriodDays() != null ? body.getPeriodDays() : periodDays;
        Map<String, Object> result = patientService.generateSummary(jwtUtil.getCurrentUserId(), days);
        Object message = result.get("message");
        return Result.ok(result, message == null ? "阶段总结处理完成" : String.valueOf(message));
    }

    // ---------- 康复师指导建议 ----------
    @GetMapping("/guidances")
    public Result<List<Map<String, Object>>> guidances() {
        return Result.ok(patientService.guidances(jwtUtil.getCurrentUserId()));
    }

    // ---------- 康复知识库（模块7：内容与元数据） ----------
    @GetMapping("/knowledge")
    public Result<List<Map<String, Object>>> knowledge(@RequestParam(required = false) String keyword,
                                                       @RequestParam(required = false) String bodyPart,
                                                       @RequestParam(required = false) String rehabStage,
                                                       @RequestParam(required = false) String category,
                                                       @RequestParam(required = false) Boolean recommendedOnly) {
        return Result.ok(patientService.knowledgeList(jwtUtil.getCurrentUserId(), keyword, bodyPart,
                rehabStage, category, recommendedOnly));
    }

    @GetMapping("/knowledge/filters")
    public Result<Map<String, Object>> knowledgeFilters() {
        return Result.ok(patientService.knowledgeFilters());
    }

    @GetMapping("/knowledge/categories")
    public Result<List<String>> knowledgeCategories() {
        return Result.ok(patientService.categories());
    }

    @GetMapping("/knowledge/{id}")
    public Result<Map<String, Object>> knowledgeDetail(@PathVariable Long id) {
        return Result.ok(patientService.knowledgeDetail(jwtUtil.getCurrentUserId(), id));
    }
}
