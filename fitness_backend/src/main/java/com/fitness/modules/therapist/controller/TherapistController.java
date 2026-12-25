package com.fitness.modules.therapist.controller;

import com.fitness.common.Result;
import com.fitness.modules.therapist.dto.GuidanceRequest;
import com.fitness.modules.therapist.dto.RejectRequest;
import com.fitness.modules.therapist.dto.TherapistProfileRequest;
import com.fitness.modules.therapist.service.TherapistService;
import com.fitness.security.JwtUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 康复师端接口（仅 therapist 角色可访问）
 */
@RestController
@RequestMapping("/api/therapist")
@RequiredArgsConstructor
public class TherapistController {

    private final TherapistService therapistService;
    private final JwtUtil jwtUtil;

    @GetMapping("/home")
    public Result<Map<String, Object>> home() {
        return Result.ok(therapistService.home(jwtUtil.getCurrentUserId()));
    }

    @GetMapping("/requests")
    public Result<List<Map<String, Object>>> requests(@RequestParam(required = false) String status,
                                                      @RequestParam(required = false) String riskLevel,
                                                      @RequestParam(required = false) String urgency,
                                                      @RequestParam(required = false) String sort,
                                                      @RequestParam(required = false) String dateFrom,
                                                      @RequestParam(required = false) String dateTo) {
        return Result.ok(therapistService.requests(jwtUtil.getCurrentUserId(), status, riskLevel,
                urgency, sort, dateFrom, dateTo));
    }

    /** 康复师端求助详情（含授权范围与撤销记录、指导建议历史版本） */
    @GetMapping("/requests/{id}")
    public Result<Map<String, Object>> requestDetail(@PathVariable Long id) {
        return Result.ok(therapistService.requestDetail(jwtUtil.getCurrentUserId(), id));
    }

    @PostMapping("/requests/{id}/accept")
    public Result<Map<String, Object>> accept(@PathVariable Long id) {
        return Result.ok(therapistService.accept(jwtUtil.getCurrentUserId(), id), "已受理申请");
    }

    @PostMapping("/requests/{id}/reject")
    public Result<Map<String, Object>> reject(@PathVariable Long id,
                                              @Valid @RequestBody(required = false) RejectRequest request) {
        String reason = request == null ? null : request.getReason();
        return Result.ok(therapistService.reject(jwtUtil.getCurrentUserId(), id, reason), "已拒绝申请");
    }

    @PostMapping("/requests/{id}/complete")
    public Result<Map<String, Object>> complete(@PathVariable Long id) {
        return Result.ok(therapistService.complete(jwtUtil.getCurrentUserId(), id), "服务已完成");
    }

    /** 查看患者数据（按申请授权范围） */
    @GetMapping("/requests/{id}/data")
    public Result<Map<String, Object>> patientData(@PathVariable Long id) {
        return Result.ok(therapistService.patientData(jwtUtil.getCurrentUserId(), id));
    }

    @PutMapping("/requests/{id}/guidance")
    public Result<Map<String, Object>> saveGuidance(@PathVariable Long id,
                                                    @Valid @RequestBody GuidanceRequest request) {
        return Result.ok(therapistService.saveGuidance(jwtUtil.getCurrentUserId(), id, request.getContent()), "指导建议已保存");
    }

    // ---------- 风险预警（模块4） ----------
    /** 本人关联的风险预警待办：默认 open（已求助待跟进），高风险优先、再按提交时间倒序 */
    @GetMapping("/risk-alerts")
    public Result<List<Map<String, Object>>> riskAlerts(@RequestParam(required = false) String status) {
        return Result.ok(therapistService.riskAlerts(jwtUtil.getCurrentUserId(), status));
    }

    /** 有中高风险预警的患者汇总（仅本人求助申请关联的预警） */
    @GetMapping("/risk-patients")
    public Result<List<Map<String, Object>>> riskPatients() {
        return Result.ok(therapistService.riskPatients(jwtUtil.getCurrentUserId()));
    }

    /** 患者风险历史详情（低/中/高全部预警记录） */
    @GetMapping("/patients/{patientId}/risk-history")
    public Result<Map<String, Object>> patientRiskHistory(@PathVariable Long patientId) {
        return Result.ok(therapistService.patientRiskHistory(jwtUtil.getCurrentUserId(), patientId));
    }

    @GetMapping("/patients")
    public Result<List<Map<String, Object>>> patients(@RequestParam(required = false) String status) {
        return Result.ok(therapistService.patients(jwtUtil.getCurrentUserId(), status));
    }

    @GetMapping("/profile")
    public Result<Map<String, Object>> profile() {
        return Result.ok(therapistService.profile(jwtUtil.getCurrentUserId()));
    }

    @PutMapping("/profile")
    public Result<Map<String, Object>> updateProfile(@Valid @RequestBody TherapistProfileRequest request) {
        return Result.ok(therapistService.updateProfile(jwtUtil.getCurrentUserId(), request), "个人资料已保存");
    }

    @GetMapping("/specialties")
    public Result<List<String>> specialties() {
        return Result.ok(therapistService.specialties());
    }
}
