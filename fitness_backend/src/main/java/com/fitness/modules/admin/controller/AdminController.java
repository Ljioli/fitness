package com.fitness.modules.admin.controller;

import com.fitness.common.Result;
import com.fitness.modules.admin.dto.AuditRequest;
import com.fitness.modules.admin.dto.CreateTherapistRequest;
import com.fitness.modules.admin.dto.KnowledgeEnabledRequest;
import com.fitness.modules.admin.dto.KnowledgeRequest;
import com.fitness.modules.admin.dto.ResetPasswordRequest;
import com.fitness.modules.admin.dto.UserStatusRequest;
import com.fitness.modules.admin.service.AdminService;
import com.fitness.security.JwtUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 管理员端接口（仅 admin 角色可访问）
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final JwtUtil jwtUtil;

    @GetMapping("/home")
    public Result<Map<String, Object>> home() {
        return Result.ok(adminService.home());
    }

    // ---------- 用户管理 ----------
    @GetMapping("/users")
    public Result<List<Map<String, Object>>> users(@RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) String role) {
        return Result.ok(adminService.users(keyword, role));
    }

    @PutMapping("/users/{id}/status")
    public Result<Map<String, Object>> updateUserStatus(@PathVariable Long id,
                                                        @Valid @RequestBody UserStatusRequest request) {
        Map<String, Object> data = adminService.updateUserStatus(jwtUtil.getCurrentUserId(), id, request.getEnabled());
        return Result.ok(data, request.getEnabled() == 1 ? "账号已启用" : "账号已禁用");
    }

    @PostMapping("/users/{id}/reset-password")
    public Result<Map<String, Object>> resetPassword(@PathVariable Long id,
                                                     @Valid @RequestBody(required = false) ResetPasswordRequest request) {
        String newPwd = request == null ? null : request.getNewPassword();
        Map<String, Object> data = adminService.resetPassword(jwtUtil.getCurrentUserId(), id, newPwd);
        return Result.ok(data, "密码已重置为 " + data.get("defaultPassword") + "，该用户下次登录需修改密码");
    }

    // ---------- 康复师账号 ----------
    @GetMapping("/therapists")
    public Result<List<Map<String, Object>>> therapists(@RequestParam(required = false) String auditStatus,
                                                        @RequestParam(required = false) String keyword) {
        return Result.ok(adminService.therapists(auditStatus, keyword));
    }

    @PostMapping("/therapists")
    public Result<Map<String, Object>> createTherapist(@Valid @RequestBody CreateTherapistRequest request) {
        Map<String, Object> data = adminService.createTherapist(jwtUtil.getCurrentUserId(), request);
        return Result.ok(data, "康复师账号已创建，初始密码：" + data.get("initialPassword"));
    }

    // ---------- 注册审核 ----------
    @GetMapping("/audits")
    public Result<List<Map<String, Object>>> audits(@RequestParam(required = false, defaultValue = "pending") String status,
                                                    @RequestParam(required = false) String keyword) {
        return Result.ok(adminService.therapists(status, keyword));
    }

    @PostMapping("/audits/{id}/approve")
    public Result<Map<String, Object>> approve(@PathVariable Long id,
                                               @RequestBody(required = false) AuditRequest request) {
        String remark = request == null ? null : request.getRemark();
        return Result.ok(adminService.approveAudit(jwtUtil.getCurrentUserId(), id, remark), "已审核通过");
    }

    @PostMapping("/audits/{id}/reject")
    public Result<Map<String, Object>> reject(@PathVariable Long id,
                                              @RequestBody(required = false) AuditRequest request) {
        String remark = request == null ? null : request.getRemark();
        return Result.ok(adminService.rejectAudit(jwtUtil.getCurrentUserId(), id, remark), "已驳回该注册申请");
    }

    // ---------- 求助业务 ----------
    @GetMapping("/requests")
    public Result<List<Map<String, Object>>> requests(@RequestParam(required = false) String status) {
        return Result.ok(adminService.requests(status));
    }

    // ---------- 康复知识管理 ----------
    @GetMapping("/knowledge/categories")
    public Result<List<String>> knowledgeCategories() {
        return Result.ok(adminService.knowledgeCategories());
    }

    @GetMapping("/knowledge/options")
    public Result<Map<String, Object>> knowledgeOptions() {
        return Result.ok(adminService.knowledgeOptions());
    }

    @GetMapping("/knowledge")
    public Result<List<Map<String, Object>>> knowledge(@RequestParam(required = false) String keyword,
                                                       @RequestParam(required = false) String category,
                                                       @RequestParam(required = false) String bodyPart,
                                                       @RequestParam(required = false) String rehabStage,
                                                       @RequestParam(required = false) String processStatus) {
        return Result.ok(adminService.knowledgeList(keyword, category, bodyPart, rehabStage, processStatus));
    }

    @PostMapping("/knowledge")
    public Result<Map<String, Object>> createKnowledge(@Valid @RequestBody KnowledgeRequest request) {
        return Result.ok(adminService.createKnowledge(jwtUtil.getCurrentUserId(), request), "知识文档已新增");
    }

    @PutMapping("/knowledge/{id}")
    public Result<Map<String, Object>> updateKnowledge(@PathVariable Long id,
                                                       @Valid @RequestBody KnowledgeRequest request) {
        return Result.ok(adminService.updateKnowledge(jwtUtil.getCurrentUserId(), id, request), "知识文档已更新");
    }

    @PutMapping("/knowledge/{id}/enabled")
    public Result<Map<String, Object>> setKnowledgeEnabled(@PathVariable Long id,
                                                           @Valid @RequestBody KnowledgeEnabledRequest request) {
        Map<String, Object> data = adminService.setKnowledgeEnabled(jwtUtil.getCurrentUserId(), id, request.getEnabled());
        return Result.ok(data, request.getEnabled() == 1 ? "知识文档已启用" : "知识文档已停用，患者端将立即不可见");
    }

    @DeleteMapping("/knowledge/{id}")
    public Result<Void> deleteKnowledge(@PathVariable Long id) {
        adminService.deleteKnowledge(jwtUtil.getCurrentUserId(), id);
        return Result.ok(null, "知识文档已删除");
    }

    // ---------- AI 服务管理（占位） ----------
    @GetMapping("/aiops")
    public Result<Map<String, Object>> aiOps() {
        return Result.ok(adminService.aiOps());
    }

    // ---------- 操作日志 ----------
    @GetMapping("/logs")
    public Result<List<Map<String, Object>>> logs() {
        return Result.ok(adminService.logs());
    }
}
