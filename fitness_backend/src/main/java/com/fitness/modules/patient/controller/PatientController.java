package com.fitness.modules.patient.controller;

import com.fitness.common.Result;
import com.fitness.modules.patient.dto.CreateRequestRequest;
import com.fitness.modules.patient.dto.DiscomfortRequest;
import com.fitness.modules.patient.dto.ExerciseRequest;
import com.fitness.modules.patient.dto.ProfileUpdateRequest;
import com.fitness.modules.patient.service.PatientService;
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

    // ---------- 求助申请 ----------
    @GetMapping("/requests")
    public Result<List<Map<String, Object>>> requests() {
        return Result.ok(patientService.requests(jwtUtil.getCurrentUserId()));
    }

    @PostMapping("/requests")
    public Result<Map<String, Object>> createRequest(@Valid @RequestBody CreateRequestRequest request) {
        return Result.ok(patientService.createRequest(jwtUtil.getCurrentUserId(), request), "求助申请已提交，请等待康复师受理");
    }

    @DeleteMapping("/requests/{id}")
    public Result<Void> withdrawRequest(@PathVariable Long id) {
        patientService.withdrawRequest(jwtUtil.getCurrentUserId(), id);
        return Result.ok(null, "申请已撤回");
    }

    // ---------- 康复记录 ----------
    @GetMapping("/records")
    public Result<Map<String, Object>> records() {
        return Result.ok(patientService.records(jwtUtil.getCurrentUserId()));
    }

    @PostMapping("/records/exercise")
    public Result<Map<String, Object>> addExercise(@Valid @RequestBody ExerciseRequest request) {
        return Result.ok(patientService.addExercise(jwtUtil.getCurrentUserId(), request), "运动记录已提交");
    }

    @PostMapping("/records/discomfort")
    public Result<Map<String, Object>> addDiscomfort(@Valid @RequestBody DiscomfortRequest request) {
        return Result.ok(patientService.addDiscomfort(jwtUtil.getCurrentUserId(), request), "不适记录已提交");
    }

    @DeleteMapping("/records/exercise/{id}")
    public Result<Void> deleteExercise(@PathVariable Long id) {
        patientService.deleteExercise(jwtUtil.getCurrentUserId(), id);
        return Result.ok(null, "记录已删除");
    }

    @DeleteMapping("/records/discomfort/{id}")
    public Result<Void> deleteDiscomfort(@PathVariable Long id) {
        patientService.deleteDiscomfort(jwtUtil.getCurrentUserId(), id);
        return Result.ok(null, "记录已删除");
    }

    // ---------- 阶段总结 ----------
    @GetMapping("/summaries")
    public Result<List<Map<String, Object>>> summaries() {
        return Result.ok(patientService.summaries(jwtUtil.getCurrentUserId()));
    }

    @PostMapping("/summaries/generate")
    public Result<Map<String, Object>> generateSummary() {
        return Result.ok(patientService.generateSummary(jwtUtil.getCurrentUserId()), "已根据近14天记录生成阶段总结");
    }

    // ---------- 康复师指导建议 ----------
    @GetMapping("/guidances")
    public Result<List<Map<String, Object>>> guidances() {
        return Result.ok(patientService.guidances(jwtUtil.getCurrentUserId()));
    }

    // ---------- 康复知识库 ----------
    @GetMapping("/knowledge")
    public Result<List<Map<String, Object>>> knowledge(@RequestParam(required = false) String keyword,
                                                       @RequestParam(required = false) String category) {
        return Result.ok(patientService.knowledgeList(keyword, category));
    }

    @GetMapping("/knowledge/categories")
    public Result<List<String>> knowledgeCategories() {
        return Result.ok(patientService.categories());
    }

    @GetMapping("/knowledge/{id}")
    public Result<Map<String, Object>> knowledgeDetail(@PathVariable Long id) {
        return Result.ok(patientService.knowledgeDetail(id));
    }
}
