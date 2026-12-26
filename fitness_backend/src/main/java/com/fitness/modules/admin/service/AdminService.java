package com.fitness.modules.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fitness.common.BizConstants;
import com.fitness.common.KnowledgeSupport;
import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.Authorization;
import com.fitness.entity.Dict;
import com.fitness.entity.HelpRequest;
import com.fitness.entity.KnowledgeChunk;
import com.fitness.entity.KnowledgeDoc;
import com.fitness.entity.Notice;
import com.fitness.entity.OperationLog;
import com.fitness.entity.Patient;
import com.fitness.entity.Therapist;
import com.fitness.entity.User;
import com.fitness.mapper.AuthorizationMapper;
import com.fitness.mapper.DictMapper;
import com.fitness.mapper.HelpRequestMapper;
import com.fitness.mapper.KnowledgeChunkMapper;
import com.fitness.mapper.KnowledgeDocMapper;
import com.fitness.mapper.NoticeMapper;
import com.fitness.mapper.OperationLogMapper;
import com.fitness.mapper.PatientMapper;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.modules.admin.dto.CreateTherapistRequest;
import com.fitness.modules.admin.dto.DictRequest;
import com.fitness.modules.admin.dto.DictUpdateRequest;
import com.fitness.modules.admin.dto.KnowledgeRequest;
import com.fitness.modules.admin.dto.NoticeRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理员端业务：工作台、用户管理（患者/管理员）、康复师账号与注册审核合并管理、
 * 求助业务查看、知识文档管理、字典管理、公告管理、操作日志。
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserMapper userMapper;
    private final PatientMapper patientMapper;
    private final TherapistMapper therapistMapper;
    private final HelpRequestMapper helpRequestMapper;
    private final AuthorizationMapper authorizationMapper;
    private final KnowledgeDocMapper knowledgeDocMapper;
    private final KnowledgeChunkMapper knowledgeChunkMapper;
    private final DictMapper dictMapper;
    private final OperationLogMapper operationLogMapper;
    private final NoticeMapper noticeMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public static final String DEFAULT_PASSWORD = "123456";

    // ================= 工作台 =================

    public Map<String, Object> home() {
        long users = count(userMapper.selectCount(new LambdaQueryWrapper<User>()
                .in(User::getRole, "patient", "admin")));
        long patients = count(patientMapper.selectCount(null));
        long therapists = count(therapistMapper.selectCount(new LambdaQueryWrapper<Therapist>()
                .eq(Therapist::getAuditStatus, "approved")));
        long pendingAudits = count(therapistMapper.selectCount(new LambdaQueryWrapper<Therapist>()
                .eq(Therapist::getAuditStatus, "pending")));
        long requests = count(helpRequestMapper.selectCount(null));
        long docs = count(knowledgeDocMapper.selectCount(null));

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("users", users);
        stats.put("patients", patients);
        stats.put("therapists", therapists);
        stats.put("pendingAudits", pendingAudits);
        stats.put("requests", requests);
        stats.put("docs", docs);

        List<Map<String, Object>> pendingList = therapistMapper.selectList(new LambdaQueryWrapper<Therapist>()
                        .eq(Therapist::getAuditStatus, "pending")
                        .orderByDesc(Therapist::getCreatedAt)
                        .orderByDesc(Therapist::getId)).stream()
                .limit(5).map(this::auditMap).collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stats", stats);
        result.put("pendingAudits", pendingList);
        return result;
    }

    // ================= 用户管理 =================

    public List<Map<String, Object>> users(String keyword, String role) {
        LambdaQueryWrapper<User> qw = new LambdaQueryWrapper<User>()
                .orderByAsc(User::getId);
        if (role != null && !role.isBlank() && !"all".equals(role)) {
            if (!"patient".equals(role) && !"admin".equals(role)) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "用户管理仅支持患者与管理员账号，康复师请前往康复师管理");
            }
            qw.eq(User::getRole, role);
        } else {
            qw.in(User::getRole, "patient", "admin");
        }
        List<User> all = userMapper.selectList(qw);
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Map<String, Object>> result = new ArrayList<>();
        for (User u : all) {
            if (!kw.isEmpty()) {
                String hay = ((u.getUsername() == null ? "" : u.getUsername()) + " "
                        + (u.getRealName() == null ? "" : u.getRealName()) + " "
                        + (u.getPhone() == null ? "" : u.getPhone())).toLowerCase();
                if (!hay.contains(kw)) {
                    continue;
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("realName", u.getRealName());
            m.put("phone", u.getPhone());
            m.put("role", u.getRole());
            m.put("roleText", roleText(u.getRole()));
            m.put("enabled", u.getEnabled());
            m.put("firstLogin", u.getFirstLogin());
            m.put("createdAt", u.getCreatedAt());
            result.add(m);
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateUserStatus(Long operatorId, Long userId, Integer enabled) {
        if (enabled == null || (enabled != 0 && enabled != 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "启用状态只能为 0 或 1");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        if ("admin".equals(user.getRole())) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "管理员账号不允许启用/禁用");
        }
        if (operatorId != null && operatorId.equals(userId)) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "不能修改当前登录账号的状态");
        }
        if (enabled.equals(user.getEnabled())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), enabled == 1 ? "该账号已是启用状态" : "该账号已是禁用状态");
        }
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getEnabled, enabled)
                .set(User::getUpdatedAt, LocalDateTime.now()));
        log(operatorId, enabled == 1 ? "启用用户" : "禁用用户", "账号 " + userTarget(user));
        User updated = userMapper.selectById(userId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", updated.getId());
        m.put("username", updated.getUsername());
        m.put("enabled", updated.getEnabled());
        return m;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> resetPassword(Long operatorId, Long userId, String newPassword) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        if ("admin".equals(user.getRole())) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "管理员账号请通过个人中心修改密码");
        }
        String pwd = (newPassword == null || newPassword.isBlank()) ? DEFAULT_PASSWORD : newPassword;
        if (pwd.length() < 6 || pwd.length() > 50) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "密码长度需为6-50位");
        }
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getPassword, passwordEncoder.encode(pwd))
                .set(User::getFirstLogin, 1)
                .set(User::getUpdatedAt, LocalDateTime.now()));
        log(operatorId, "重置用户密码", "账号 " + userTarget(user) + "，重置后首次登录需改密");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("username", user.getUsername());
        m.put("defaultPassword", pwd);
        m.put("firstLogin", 1);
        return m;
    }

    // ================= 康复师账号 / 注册审核（合并管理） =================

    /**
     * 康复师账号与注册审核合并列表，使用互斥状态页签：
     * disabled（已停用，账号 enabled=0，优先于审核状态）/ pending（待审核）/
     * approved（已通过）/ rejected（已驳回）；all 表示全部。
     */
    public List<Map<String, Object>> therapists(String status, String keyword) {
        String filter = status == null ? "" : status.trim();
        if (!filter.isEmpty() && !"all".equals(filter)
                && !List.of("pending", "approved", "rejected", "disabled").contains(filter)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的康复师状态筛选");
        }
        LambdaQueryWrapper<Therapist> qw = new LambdaQueryWrapper<Therapist>()
                .orderByDesc(Therapist::getCreatedAt)
                .orderByDesc(Therapist::getId);
        List<Therapist> list = therapistMapper.selectList(qw);
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Map<String, Object>> result = new ArrayList<>();
        if (list == null) {
            return result;
        }
        for (Therapist t : list) {
            User u = userMapper.selectById(t.getUserId());
            if (u == null || !"therapist".equals(u.getRole())) {
                continue;
            }
            String statusKey = therapistStatusKey(t, u);
            if (!filter.isEmpty() && !"all".equals(filter) && !filter.equals(statusKey)) {
                continue;
            }
            if (!kw.isEmpty()) {
                String hay = ((u.getUsername() == null ? "" : u.getUsername()) + " "
                        + (u.getRealName() == null ? "" : u.getRealName()) + " "
                        + (t.getSpecialty() == null ? "" : t.getSpecialty())).toLowerCase();
                if (!hay.contains(kw)) {
                    continue;
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("therapistId", t.getId());
            m.put("id", t.getId());
            m.put("userId", u.getId());
            m.put("username", u.getUsername());
            m.put("realName", u.getRealName());
            m.put("name", u.getRealName());
            m.put("phone", u.getPhone());
            m.put("avatarUrl", u.getAvatarUrl());
            m.put("specialty", t.getSpecialty());
            m.put("title", t.getTitle());
            m.put("institution", t.getInstitution());
            m.put("yearsOfExperience", t.getYearsOfExperience());
            m.put("introduction", t.getIntroduction());
            m.put("auditStatus", t.getAuditStatus());
            m.put("auditStatusText", auditText(t.getAuditStatus()));
            m.put("statusKey", statusKey);
            m.put("statusKeyText", therapistStatusText(statusKey));
            m.put("auditRemark", t.getAuditRemark());
            m.put("auditorId", t.getAuditorId());
            m.put("auditedAt", t.getAuditedAt());
            m.put("source", t.getSource());
            m.put("sourceText", "admin_created".equals(t.getSource()) ? "管理员创建" : "自主注册");
            m.put("enabled", u.getEnabled());
            m.put("firstLogin", u.getFirstLogin());
            m.put("createdAt", t.getCreatedAt());
            m.put("submitAt", t.getCreatedAt());
            result.add(m);
        }
        return result;
    }

    /** 康复师四个状态页签的数量（互斥口径与列表一致） */
    public Map<String, Object> therapistSummary() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("pending", 0L);
        counts.put("approved", 0L);
        counts.put("rejected", 0L);
        counts.put("disabled", 0L);
        List<Therapist> list = therapistMapper.selectList(new LambdaQueryWrapper<Therapist>());
        if (list != null) {
            for (Therapist t : list) {
                User u = userMapper.selectById(t.getUserId());
                if (u == null || !"therapist".equals(u.getRole())) {
                    continue;
                }
                String key = therapistStatusKey(t, u);
                counts.merge(key, 1L, Long::sum);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pending", counts.get("pending"));
        result.put("approved", counts.get("approved"));
        result.put("rejected", counts.get("rejected"));
        result.put("disabled", counts.get("disabled"));
        result.put("total", counts.values().stream().mapToLong(Long::longValue).sum());
        return result;
    }

    private String therapistStatusKey(Therapist t, User u) {
        if (u.getEnabled() == null || u.getEnabled() != 1) {
            return "disabled";
        }
        String audit = t.getAuditStatus() == null ? "" : t.getAuditStatus();
        if (List.of("pending", "approved", "rejected").contains(audit)) {
            return audit;
        }
        return "pending";
    }

    private static String therapistStatusText(String key) {
        if ("approved".equals(key)) return "已通过";
        if ("rejected".equals(key)) return "已驳回";
        if ("disabled".equals(key)) return "已停用";
        if ("pending".equals(key)) return "待审核";
        return key == null ? "" : key;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createTherapist(Long operatorId, CreateTherapistRequest req) {
        String username = req.getUsername().trim();
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "用户名已存在，请更换");
        }
        String specialty = req.getSpecialty().trim();
        checkSpecialty(specialty);

        String rawPwd = (req.getPassword() == null || req.getPassword().isBlank()) ? DEFAULT_PASSWORD : req.getPassword();
        if (rawPwd.length() < 6 || rawPwd.length() > 50) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "密码长度需为6-50位");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(rawPwd));
        user.setRealName(req.getRealName().trim());
        user.setPhone(req.getPhone());
        user.setRole("therapist");
        user.setEnabled(1);
        user.setFirstLogin(1);
        userMapper.insert(user);

        Therapist therapist = new Therapist();
        therapist.setUserId(user.getId());
        therapist.setSpecialty(specialty);
        therapist.setTitle(req.getTitle());
        therapist.setIntroduction(req.getIntroduction());
        therapist.setAuditStatus("approved");
        therapist.setAuditRemark("管理员创建，默认审核通过");
        therapist.setAuditorId(operatorId);
        therapist.setAuditedAt(LocalDateTime.now());
        therapist.setSource("admin_created");
        therapistMapper.insert(therapist);

        log(operatorId, "创建康复师账号", "账号 " + userTarget(user) + "，初始密码已生成");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("therapistId", therapist.getId());
        m.put("userId", user.getId());
        m.put("username", username);
        m.put("realName", user.getRealName());
        m.put("initialPassword", rawPwd);
        m.put("firstLogin", 1);
        return m;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> approveAudit(Long operatorId, Long therapistId, String remark) {
        Therapist therapist = requirePendingAudit(therapistId);
        String text = remark == null || remark.isBlank() ? "审核通过" : remark.trim();
        if (text.length() > 500) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "审核意见不能超过500字");
        }
        LocalDateTime now = LocalDateTime.now();
        therapistMapper.update(null, new LambdaUpdateWrapper<Therapist>()
                .eq(Therapist::getId, therapist.getId())
                .set(Therapist::getAuditStatus, "approved")
                .set(Therapist::getAuditRemark, text)
                .set(Therapist::getAuditorId, operatorId)
                .set(Therapist::getAuditedAt, now)
                .set(Therapist::getUpdatedAt, now));
        User u = userMapper.selectById(therapist.getUserId());
        log(operatorId, "审核通过康复师注册", "康复师 " + (u == null ? "ID " + therapistId : userTarget(u)) + "，审核意见：" + text);
        return auditMap(therapistMapper.selectById(therapistId));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> rejectAudit(Long operatorId, Long therapistId, String remark) {
        Therapist therapist = requirePendingAudit(therapistId);
        String text = remark == null ? "" : remark.trim();
        if (text.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "请填写驳回原因");
        }
        if (text.length() > 500) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "驳回原因不能超过500字");
        }
        LocalDateTime now = LocalDateTime.now();
        therapistMapper.update(null, new LambdaUpdateWrapper<Therapist>()
                .eq(Therapist::getId, therapist.getId())
                .set(Therapist::getAuditStatus, "rejected")
                .set(Therapist::getAuditRemark, text)
                .set(Therapist::getAuditorId, operatorId)
                .set(Therapist::getAuditedAt, now)
                .set(Therapist::getUpdatedAt, now));
        User u = userMapper.selectById(therapist.getUserId());
        log(operatorId, "驳回康复师注册", "康复师 " + (u == null ? "ID " + therapistId : userTarget(u)) + "，原因：" + text);
        return auditMap(therapistMapper.selectById(therapistId));
    }

    // ================= 求助业务 =================

    public List<Map<String, Object>> requests(String status) {
        LambdaQueryWrapper<HelpRequest> qw = new LambdaQueryWrapper<HelpRequest>()
                .orderByDesc(HelpRequest::getCreatedAt)
                .orderByDesc(HelpRequest::getId);
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            if (!List.of("pending", "serving", "completed", "rejected", "withdrawn").contains(status)) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的申请状态筛选");
            }
            qw.eq(HelpRequest::getStatus, status);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (HelpRequest r : helpRequestMapper.selectList(qw)) {
            Patient p = patientMapper.selectById(r.getPatientId());
            User pUser = p == null ? null : userMapper.selectById(p.getUserId());
            Therapist t = therapistMapper.selectById(r.getTherapistId());
            User tUser = t == null ? null : userMapper.selectById(t.getUserId());
            List<Authorization> authRows = authorizationMapper.selectList(new LambdaQueryWrapper<Authorization>()
                    .eq(Authorization::getRequestId, r.getId()));
            List<String> types = new ArrayList<>();
            types.add("basic");
            java.util.Set<String> activeTypes = new java.util.LinkedHashSet<>();
            if (authRows != null) {
                for (Authorization a : authRows) {
                    if (a.getAuthType() != null && a.getRevokedAt() == null) {
                        activeTypes.add(a.getAuthType());
                    }
                }
            }
            for (String type : new String[]{"exercise", "discomfort", "ai_summary"}) {
                if (activeTypes.contains(type)) {
                    types.add(type);
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("patientId", r.getPatientId());
            m.put("patientName", pUser == null ? "未知患者" : pUser.getRealName());
            m.put("therapistId", r.getTherapistId());
            m.put("therapistName", tUser == null ? "未知康复师" : tUser.getRealName());
            m.put("description", r.getDescription());
            m.put("requestType", r.getRequestType() == null ? "other" : r.getRequestType());
            m.put("requestTypeText", BizConstants.requestTypeText(r.getRequestType() == null ? "other" : r.getRequestType()));
            m.put("urgency", r.getUrgency() == null ? "normal" : r.getUrgency());
            m.put("urgencyText", BizConstants.urgencyText(r.getUrgency() == null ? "normal" : r.getUrgency()));
            m.put("status", r.getStatus());
            m.put("statusText", BizConstants.statusText(r.getStatus()));
            m.put("rejectReason", r.getRejectReason());
            m.put("authTypes", types);
            m.put("authScope", BizConstants.joinAuthScope(types));
            m.put("createdAt", r.getCreatedAt());
            m.put("acceptedAt", r.getAcceptedAt());
            m.put("completedAt", r.getCompletedAt());
            m.put("withdrawnAt", r.getWithdrawnAt());
            result.add(m);
        }
        return result;
    }

    // ================= 康复知识管理 =================

    public List<String> knowledgeCategories() {
        return dictMapper.selectList(new LambdaQueryWrapper<Dict>()
                        .eq(Dict::getDictType, "knowledge_category")
                        .eq(Dict::getEnabled, 1)
                        .orderByAsc(Dict::getSort)).stream()
                .map(Dict::getDictName).collect(Collectors.toList());
    }

    public Map<String, Object> knowledgeOptions() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("categories", knowledgeCategories());
        m.put("bodyPartOptions", dictOptions("injury_part"));
        m.put("rehabStageOptions", dictOptions("rehab_stage"));
        m.put("processStatusOptions", KnowledgeSupport.processStatusOptions());
        return m;
    }

    public List<Map<String, Object>> knowledgeList(String keyword, String category) {
        return knowledgeList(keyword, category, null, null, null);
    }

    public List<Map<String, Object>> knowledgeList(String keyword, String category,
                                                   String bodyPart, String rehabStage, String processStatus) {
        LambdaQueryWrapper<KnowledgeDoc> qw = new LambdaQueryWrapper<KnowledgeDoc>()
                .orderByDesc(KnowledgeDoc::getUpdatedAt)
                .orderByDesc(KnowledgeDoc::getId);
        String cat = normalizeFilter(category);
        if (cat != null) {
            qw.eq(KnowledgeDoc::getCategory, cat);
        }
        String part = normalizeFilter(bodyPart);
        if (part != null) {
            qw.eq(KnowledgeDoc::getBodyPart, part);
        }
        String stage = normalizeFilter(rehabStage);
        if (stage != null) {
            qw.eq(KnowledgeDoc::getRehabStage, stage);
        }
        String status = normalizeFilter(processStatus);
        if (status != null) {
            qw.eq(KnowledgeDoc::getProcessStatus, status);
        }
        List<KnowledgeDoc> docs = knowledgeDocMapper.selectList(qw);
        List<Map<String, Object>> result = new ArrayList<>();
        if (docs == null) {
            return result;
        }
        for (KnowledgeDoc d : docs) {
            if (!KnowledgeSupport.matchesKeyword(d, keyword)) {
                continue;
            }
            result.add(knowledgeMap(d));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createKnowledge(Long operatorId, KnowledgeRequest req) {
        KnowledgeDoc doc = new KnowledgeDoc();
        applyKnowledgeRequest(doc, req, true);
        knowledgeDocMapper.insert(doc);
        log(operatorId, "新增知识文档", "文档《" + doc.getTitle() + "》（分类：" + doc.getCategory()
                + "，处理状态：" + doc.getProcessStatus() + "）");
        return knowledgeMap(knowledgeDocMapper.selectById(doc.getId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateKnowledge(Long operatorId, Long id, KnowledgeRequest req) {
        KnowledgeDoc doc = knowledgeDocMapper.selectById(id);
        if (doc == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "知识文档不存在");
        }
        applyKnowledgeRequest(doc, req, false);
        knowledgeDocMapper.updateById(doc);
        log(operatorId, "编辑知识文档", "文档《" + doc.getTitle() + "》（处理状态："
                + doc.getProcessStatus() + "，启用：" + doc.getEnabled() + "）");
        return knowledgeMap(knowledgeDocMapper.selectById(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> setKnowledgeEnabled(Long operatorId, Long id, Integer enabled) {
        if (enabled == null || (enabled != 0 && enabled != 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "启用状态只能为 0 或 1");
        }
        KnowledgeDoc doc = knowledgeDocMapper.selectById(id);
        if (doc == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "知识文档不存在");
        }
        if (Integer.valueOf(enabled).equals(doc.getEnabled())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(),
                    enabled == 1 ? "知识文档已是启用状态" : "知识文档已是停用状态");
        }
        if (enabled == 1 && !canEnable(doc.getProcessStatus(), doc.getContent())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                    "仅处理状态为 success 且正文非空的知识文档可以启用");
        }
        doc.setEnabled(enabled);
        doc.setUpdatedAt(LocalDateTime.now());
        knowledgeDocMapper.updateById(doc);
        log(operatorId, enabled == 1 ? "启用知识文档" : "停用知识文档", "文档《" + doc.getTitle() + "》");
        return knowledgeMap(knowledgeDocMapper.selectById(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteKnowledge(Long operatorId, Long id) {
        KnowledgeDoc doc = knowledgeDocMapper.selectById(id);
        if (doc == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "知识文档不存在");
        }
        knowledgeChunkMapper.delete(new LambdaQueryWrapper<KnowledgeChunk>().eq(KnowledgeChunk::getDocId, id));
        knowledgeDocMapper.deleteById(id);
        log(operatorId, "删除知识文档", "文档《" + doc.getTitle() + "》（关联知识片段一并删除）");
    }

    /** AI 服务管理页：当前仅返回本地文档处理队列，不调用外部 AI 服务 */
    public Map<String, Object> aiOps() {
        List<Map<String, Object>> docs = knowledgeDocMapper.selectList(new LambdaQueryWrapper<KnowledgeDoc>()
                        .orderByDesc(KnowledgeDoc::getUpdatedAt).orderByDesc(KnowledgeDoc::getId)).stream()
                .map(d -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", d.getId());
                    m.put("title", d.getTitle());
                    m.put("category", d.getCategory());
                    m.put("processStatus", d.getProcessStatus());
                    m.put("processStatusText", KnowledgeSupport.processStatusText(d.getProcessStatus()));
                    m.put("failureReason", d.getFailureReason());
                    m.put("enabled", d.getEnabled());
                    m.put("updatedAt", d.getUpdatedAt());
                    return m;
                }).collect(Collectors.toList());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("aiEnabled", false);
        m.put("message", "AI 服务尚未接入，以下为知识文档处理队列（仅管理员可见）");
        m.put("docs", docs);
        return m;
    }

    // ================= 字典管理 =================

    private static final Map<String, String> DICT_TYPE_LABELS = Map.ofEntries(
            Map.entry("specialty", "专业方向"),
            Map.entry("injury_part", "受伤部位"),
            Map.entry("rehab_stage", "康复阶段"),
            Map.entry("knowledge_category", "知识分类"),
            Map.entry("exercise_item", "运动项目"),
            Map.entry("symptom_type", "症状类型"),
            Map.entry("severity", "严重程度"),
            Map.entry("intensity", "运动强度"),
            Map.entry("completion_status", "完成情况"),
            Map.entry("trigger_scene", "触发场景")
    );

    /** 字典类型列表（用于管理页筛选与新增时选择） */
    public List<Map<String, Object>> dictTypes() {
        List<Dict> all = dictMapper.selectList(new LambdaQueryWrapper<Dict>()
                .orderByAsc(Dict::getDictType).orderByAsc(Dict::getSort).orderByAsc(Dict::getId));
        Map<String, Long> counts = new LinkedHashMap<>();
        if (all != null) {
            for (Dict d : all) {
                if (d.getDictType() != null) {
                    counts.merge(d.getDictType(), 1L, Long::sum);
                }
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, Long> e : counts.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", e.getKey());
            item.put("label", dictTypeLabel(e.getKey()));
            item.put("count", e.getValue());
            result.add(item);
        }
        return result;
    }

    public List<Map<String, Object>> dicts(String dictType, String keyword) {
        LambdaQueryWrapper<Dict> qw = new LambdaQueryWrapper<Dict>()
                .orderByAsc(Dict::getDictType).orderByAsc(Dict::getSort).orderByAsc(Dict::getId);
        String type = normalizeFilter(dictType);
        if (type != null) {
            qw.eq(Dict::getDictType, type);
        }
        List<Dict> list = dictMapper.selectList(qw);
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Map<String, Object>> result = new ArrayList<>();
        if (list == null) {
            return result;
        }
        for (Dict d : list) {
            if (!kw.isEmpty()) {
                String hay = ((d.getDictType() == null ? "" : d.getDictType()) + " "
                        + (d.getDictCode() == null ? "" : d.getDictCode()) + " "
                        + (d.getDictName() == null ? "" : d.getDictName())).toLowerCase();
                if (!hay.contains(kw)) {
                    continue;
                }
            }
            result.add(dictMap(d));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createDict(Long operatorId, DictRequest req) {
        String dictType = limitText(req.getDictType(), 50, "字典类型");
        if (dictType == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "字典类型不能为空");
        }
        String dictCode = limitText(req.getDictCode(), 50, "字典编码");
        if (dictCode == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "字典编码不能为空");
        }
        if (!dictCode.matches("^[A-Za-z0-9_]+$")) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "字典编码仅支持字母、数字和下划线");
        }
        String dictName = limitText(req.getDictName(), 100, "字典名称");
        if (dictName == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "字典名称不能为空");
        }
        Integer sort = req.getSort() == null ? 0 : req.getSort();
        Integer enabled = req.getEnabled() == null ? 1 : req.getEnabled();
        checkEnabledValue(enabled);
        Long exists = dictMapper.selectCount(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, dictType).eq(Dict::getDictCode, dictCode));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "同类型下字典编码已存在，请更换");
        }
        Dict dict = new Dict();
        dict.setDictType(dictType);
        dict.setDictCode(dictCode);
        dict.setDictName(dictName);
        dict.setSort(sort);
        dict.setEnabled(enabled);
        dictMapper.insert(dict);
        log(operatorId, "新增字典项", "字典 " + dictTypeLabel(dictType) + "（" + dictType + "）新增 "
                + dictCode + "（" + dictName + "），启用：" + enabled);
        Dict saved = dict.getId() == null ? null : dictMapper.selectById(dict.getId());
        return dictMap(saved == null ? dict : saved);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateDict(Long operatorId, Long id, DictUpdateRequest req) {
        Dict dict = dictMapper.selectById(id);
        if (dict == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "字典项不存在");
        }
        String dictName = limitText(req.getDictName(), 100, "字典名称");
        if (dictName == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "字典名称不能为空");
        }
        Integer sort = req.getSort() == null ? (dict.getSort() == null ? 0 : dict.getSort()) : req.getSort();
        Integer enabled = req.getEnabled() == null ? dict.getEnabled() : req.getEnabled();
        checkEnabledValue(enabled);
        dict.setDictName(dictName);
        dict.setSort(sort);
        dict.setEnabled(enabled);
        dictMapper.updateById(dict);
        log(operatorId, "编辑字典项", "字典 " + dictTypeLabel(dict.getDictType()) + "（" + dict.getDictType()
                + "）项 " + dict.getDictCode() + " 更新为：" + dictName + "，排序：" + sort + "，启用：" + enabled);
        Dict saved = dictMapper.selectById(id);
        return dictMap(saved == null ? dict : saved);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> setDictEnabled(Long operatorId, Long id, Integer enabled) {
        checkEnabledValue(enabled);
        Dict dict = dictMapper.selectById(id);
        if (dict == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "字典项不存在");
        }
        if (enabled.equals(dict.getEnabled())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(),
                    enabled == 1 ? "该字典项已是启用状态" : "该字典项已是停用状态");
        }
        dict.setEnabled(enabled);
        dictMapper.updateById(dict);
        log(operatorId, enabled == 1 ? "启用字典项" : "停用字典项", "字典 " + dictTypeLabel(dict.getDictType())
                + "（" + dict.getDictType() + "）项 " + dict.getDictCode() + "（" + dict.getDictName() + "）");
        Dict saved = dictMapper.selectById(id);
        return dictMap(saved == null ? dict : saved);
    }

    private Map<String, Object> dictMap(Dict d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("dictType", d.getDictType());
        m.put("dictTypeText", dictTypeLabel(d.getDictType()));
        m.put("dictCode", d.getDictCode());
        m.put("dictName", d.getDictName());
        m.put("sort", d.getSort());
        m.put("enabled", d.getEnabled());
        return m;
    }

    private static String dictTypeLabel(String type) {
        if (type == null) return "";
        return DICT_TYPE_LABELS.getOrDefault(type, type);
    }

    private static void checkEnabledValue(Integer enabled) {
        if (enabled == null || (enabled != 0 && enabled != 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "启用状态只能为 0 或 1");
        }
    }

    // ================= 公告管理 =================

    public List<Map<String, Object>> notices(String keyword) {
        List<Notice> list = noticeMapper.selectList(new LambdaQueryWrapper<Notice>()
                .orderByDesc(Notice::getCreatedAt).orderByDesc(Notice::getId));
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Map<String, Object>> result = new ArrayList<>();
        if (list == null) {
            return result;
        }
        for (Notice n : list) {
            if (!kw.isEmpty()) {
                String hay = ((n.getTitle() == null ? "" : n.getTitle()) + " "
                        + (n.getContent() == null ? "" : n.getContent())).toLowerCase();
                if (!hay.contains(kw)) {
                    continue;
                }
            }
            result.add(noticeMap(n));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createNotice(Long operatorId, NoticeRequest req) {
        String title = limitText(req.getTitle(), 200, "公告标题");
        if (title == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "公告标题不能为空");
        }
        String content = limitText(req.getContent(), 4000, "公告正文");
        if (content == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "公告正文不能为空");
        }
        Integer enabled = req.getEnabled() == null ? 0 : req.getEnabled();
        checkEnabledValue(enabled);
        Notice notice = new Notice();
        notice.setTitle(title);
        notice.setContent(content);
        notice.setEnabled(enabled);
        notice.setCreatedAt(LocalDateTime.now());
        noticeMapper.insert(notice);
        log(operatorId, "新增公告", "公告 #" + notice.getId() + "《" + title + "》，发布：" + enabled);
        Notice saved = notice.getId() == null ? null : noticeMapper.selectById(notice.getId());
        return noticeMap(saved == null ? notice : saved);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateNotice(Long operatorId, Long id, NoticeRequest req) {
        Notice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "公告不存在");
        }
        String title = limitText(req.getTitle(), 200, "公告标题");
        if (title == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "公告标题不能为空");
        }
        String content = limitText(req.getContent(), 4000, "公告正文");
        if (content == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "公告正文不能为空");
        }
        Integer enabled = req.getEnabled() == null ? notice.getEnabled() : req.getEnabled();
        checkEnabledValue(enabled);
        notice.setTitle(title);
        notice.setContent(content);
        notice.setEnabled(enabled);
        noticeMapper.updateById(notice);
        log(operatorId, "编辑公告", "公告 #" + id + "《" + title + "》，发布：" + enabled);
        Notice saved = noticeMapper.selectById(id);
        return noticeMap(saved == null ? notice : saved);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> setNoticeEnabled(Long operatorId, Long id, Integer enabled) {
        checkEnabledValue(enabled);
        Notice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "公告不存在");
        }
        if (enabled.equals(notice.getEnabled())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(),
                    enabled == 1 ? "该公告已是发布状态" : "该公告已是未发布状态");
        }
        notice.setEnabled(enabled);
        noticeMapper.updateById(notice);
        log(operatorId, enabled == 1 ? "发布公告" : "取消发布公告", "公告 #" + id + "《" + notice.getTitle() + "》");
        Notice saved = noticeMapper.selectById(id);
        return noticeMap(saved == null ? notice : saved);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteNotice(Long operatorId, Long id) {
        Notice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "公告不存在");
        }
        noticeMapper.deleteById(id);
        log(operatorId, "删除公告", "公告 #" + id + "《" + notice.getTitle() + "》");
    }

    private Map<String, Object> noticeMap(Notice n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.getId());
        m.put("title", n.getTitle());
        m.put("content", n.getContent());
        m.put("enabled", n.getEnabled());
        m.put("createdAt", n.getCreatedAt());
        return m;
    }

    // ================= 操作日志 =================

    public List<Map<String, Object>> logs() {
        return logs(null, null);
    }

    public List<Map<String, Object>> logs(String keyword, String operation) {
        LambdaQueryWrapper<OperationLog> qw = new LambdaQueryWrapper<OperationLog>()
                .orderByDesc(OperationLog::getCreatedAt).orderByDesc(OperationLog::getId)
                .last("LIMIT 200");
        String op = normalizeFilter(operation);
        if (op != null) {
            qw.eq(OperationLog::getOperation, op);
        }
        List<OperationLog> list = operationLogMapper.selectList(qw);
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Map<String, Object>> result = new ArrayList<>();
        if (list == null) {
            return result;
        }
        for (OperationLog l : list) {
            User u = l.getOperatorId() == null ? null : userMapper.selectById(l.getOperatorId());
            String operatorName = u == null ? "系统" : (u.getRealName() == null ? u.getUsername() : u.getRealName());
            if (!kw.isEmpty()) {
                String hay = (operatorName + " "
                        + (u == null || u.getUsername() == null ? "" : u.getUsername()) + " "
                        + (l.getOperation() == null ? "" : l.getOperation()) + " "
                        + (l.getDetail() == null ? "" : l.getDetail())).toLowerCase();
                if (!hay.contains(kw)) {
                    continue;
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.getId());
            m.put("operatorId", l.getOperatorId());
            m.put("operatorName", operatorName);
            m.put("operatorUsername", u == null ? null : u.getUsername());
            m.put("operatorRoleText", u == null ? "系统" : roleText(u.getRole()));
            m.put("operation", l.getOperation());
            m.put("detail", l.getDetail());
            m.put("createdAt", l.getCreatedAt());
            result.add(m);
        }
        return result;
    }

    public List<String> logOperations() {
        List<OperationLog> list = operationLogMapper.selectList(new LambdaQueryWrapper<OperationLog>()
                .select(OperationLog::getOperation).orderByDesc(OperationLog::getId));
        Set<String> ops = new LinkedHashSet<>();
        if (list != null) {
            for (OperationLog l : list) {
                if (l.getOperation() != null && !l.getOperation().isBlank()) {
                    ops.add(l.getOperation());
                }
            }
        }
        List<String> result = new ArrayList<>(ops);
        result.sort(Comparator.naturalOrder());
        return result;
    }

    // ================= 私有方法 =================

    private Therapist requirePendingAudit(Long therapistId) {
        Therapist therapist = therapistMapper.selectById(therapistId);
        if (therapist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "康复师注册申请不存在");
        }
        if (!"pending".equals(therapist.getAuditStatus())) {
            throw new BusinessException(ResultCode.CONFLICT.getCode(), "该注册申请已审核，请勿重复操作");
        }
        return therapist;
    }

    private Map<String, Object> auditMap(Therapist t) {
        User u = userMapper.selectById(t.getUserId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("therapistId", t.getId());
        m.put("id", t.getId());
        m.put("userId", t.getUserId());
        m.put("username", u == null ? "" : u.getUsername());
        m.put("realName", u == null ? "" : u.getRealName());
        m.put("name", u == null ? "" : u.getRealName());
        m.put("phone", u == null ? "" : u.getPhone());
        m.put("avatarUrl", u == null ? null : u.getAvatarUrl());
        m.put("specialty", t.getSpecialty());
        m.put("title", t.getTitle());
        m.put("institution", t.getInstitution());
        m.put("yearsOfExperience", t.getYearsOfExperience());
        m.put("introduction", t.getIntroduction());
        m.put("auditStatus", t.getAuditStatus());
        m.put("auditStatusText", auditText(t.getAuditStatus()));
        m.put("status", t.getAuditStatus());
        m.put("auditRemark", t.getAuditRemark());
        m.put("auditorId", t.getAuditorId());
        m.put("auditedAt", t.getAuditedAt());
        m.put("source", t.getSource());
        m.put("sourceText", "admin_created".equals(t.getSource()) ? "管理员创建" : "自主注册");
        m.put("enabled", u == null ? null : u.getEnabled());
        m.put("createdAt", t.getCreatedAt());
        m.put("submitAt", t.getCreatedAt());
        return m;
    }

    private static String userTarget(User u) {
        String role = roleText(u.getRole());
        String name = u.getRealName() == null ? "" : u.getRealName();
        return role + " " + u.getUsername() + "（" + name + "，ID " + u.getId() + "）";
    }

    private Map<String, Object> knowledgeMap(KnowledgeDoc d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("title", d.getTitle());
        m.put("category", d.getCategory());
        m.put("bodyPart", d.getBodyPart());
        m.put("bodyPartText", dictName("injury_part", d.getBodyPart()));
        m.put("injuryType", d.getInjuryType());
        m.put("rehabStage", d.getRehabStage());
        m.put("rehabStageText", dictName("rehab_stage", d.getRehabStage()));
        m.put("tags", KnowledgeSupport.splitTags(d.getTags()));
        m.put("description", d.getDescription());
        m.put("content", d.getContent());
        m.put("source", d.getSource());
        m.put("contraindications", d.getContraindications());
        m.put("fileUrl", d.getFileUrl());
        m.put("processStatus", d.getProcessStatus());
        m.put("processStatusText", KnowledgeSupport.processStatusText(d.getProcessStatus()));
        m.put("status", d.getProcessStatus());
        m.put("failureReason", d.getFailureReason());
        m.put("enabled", d.getEnabled());
        m.put("createdAt", d.getCreatedAt());
        m.put("updatedAt", d.getUpdatedAt());
        return m;
    }

    /** 填充并校验知识文档内容与元数据（新增/编辑共用） */
    private void applyKnowledgeRequest(KnowledgeDoc doc, KnowledgeRequest req, boolean creating) {
        String title = limitText(req.getTitle(), 200, "标题");
        if (title == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "文档标题不能为空");
        }
        String category = limitText(req.getCategory(), 50, "分类");
        if (category == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "请选择知识分类");
        }
        checkKnowledgeCategory(category);

        String bodyPart = limitText(req.getBodyPart(), 50, "适用部位编码");
        if (bodyPart != null) {
            checkDictCode("injury_part", bodyPart, "适用部位不在可选范围内，请重新选择");
        }
        String rehabStage = limitText(req.getRehabStage(), 30, "康复阶段编码");
        if (rehabStage != null) {
            checkDictCode("rehab_stage", rehabStage, "康复阶段不在可选范围内，请重新选择");
        }
        String injuryType = limitText(req.getInjuryType(), 100, "损伤类型");
        String tags = limitText(KnowledgeSupport.normalizeTags(req.getTags()), 500, "标签");
        String description = limitText(req.getDescription(), 500, "文档描述");
        String content = limitText(req.getContent(), 100000, "正文");
        String source = limitText(req.getSource(), 200, "来源");
        String contraindications = limitText(req.getContraindications(), 1000, "禁忌与注意事项");
        String fileUrl = limitText(req.getFileUrl(), 255, "文件地址");

        String status;
        if (req.getProcessStatus() == null) {
            status = creating ? KnowledgeSupport.STATUS_PENDING : doc.getProcessStatus();
        } else {
            status = KnowledgeSupport.trimToNull(req.getProcessStatus());
            if (status == null) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "处理状态不能为空");
            }
            status = status.toLowerCase(java.util.Locale.ROOT);
        }
        if (!KnowledgeSupport.isValidProcessStatus(status)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                    "处理状态仅支持 pending、processing、success、failed");
        }
        if (KnowledgeSupport.STATUS_SUCCESS.equals(status) && content == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                    "处理状态为 success 时必须填写知识正文");
        }

        Integer enabled = req.getEnabled();
        if (enabled == null) {
            enabled = creating ? 0 : doc.getEnabled();
        }
        if (enabled == null) {
            enabled = 0;
        }
        if (enabled != 0 && enabled != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "启用状态只能为 0 或 1");
        }
        if (enabled == 1 && !canEnable(status, content)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                    "仅处理状态为 success 且正文非空的知识文档可以启用");
        }
        String failureReason = KnowledgeSupport.STATUS_FAILED.equals(status)
                ? limitText(req.getFailureReason(), 500, "失败原因") : null;

        doc.setTitle(title);
        doc.setCategory(category);
        doc.setBodyPart(bodyPart);
        doc.setInjuryType(injuryType);
        doc.setRehabStage(rehabStage);
        doc.setTags(tags);
        doc.setDescription(description);
        doc.setContent(content);
        doc.setSource(source);
        doc.setContraindications(contraindications);
        doc.setFileUrl(fileUrl);
        doc.setProcessStatus(status);
        doc.setFailureReason(failureReason);
        doc.setEnabled(enabled);
        doc.setUpdatedAt(LocalDateTime.now());
    }

    private boolean canEnable(String processStatus, String content) {
        return KnowledgeSupport.STATUS_SUCCESS.equals(processStatus)
                && KnowledgeSupport.trimToNull(content) != null;
    }

    private List<Map<String, String>> dictOptions(String dictType) {
        List<Map<String, String>> list = new ArrayList<>();
        List<Dict> dicts = dictMapper.selectList(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, dictType)
                .eq(Dict::getEnabled, 1)
                .orderByAsc(Dict::getSort)
                .orderByAsc(Dict::getId));
        if (dicts == null) {
            return list;
        }
        for (Dict d : dicts) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("code", d.getDictCode());
            item.put("name", d.getDictName());
            list.add(item);
        }
        return list;
    }

    private String dictName(String dictType, String code) {
        String value = KnowledgeSupport.trimToNull(code);
        if (value == null) {
            return null;
        }
        Dict d = dictMapper.selectOne(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, dictType)
                .eq(Dict::getDictCode, value)
                .last("LIMIT 1"));
        return d == null ? value : d.getDictName();
    }

    private void checkDictCode(String dictType, String code, String message) {
        Long c = dictMapper.selectCount(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, dictType)
                .eq(Dict::getDictCode, code)
                .eq(Dict::getEnabled, 1));
        if (c == null || c == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), message);
        }
    }

    private static String normalizeFilter(String value) {
        String v = KnowledgeSupport.trimToNull(value);
        if (v == null || "全部".equals(v) || "all".equalsIgnoreCase(v)) {
            return null;
        }
        return v;
    }

    private static String limitText(String value, int maxLength, String label) {
        String v = KnowledgeSupport.trimToNull(value);
        if (v != null && v.length() > maxLength) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), label + "不能超过" + maxLength + "字");
        }
        return v;
    }

    private void checkSpecialty(String specialty) {
        Long c = dictMapper.selectCount(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, "specialty")
                .eq(Dict::getDictName, specialty)
                .eq(Dict::getEnabled, 1));
        if (c == null || c == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的专业方向，请从字典中选择");
        }
    }

    private void checkKnowledgeCategory(String category) {
        Long c = dictMapper.selectCount(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDictType, "knowledge_category")
                .eq(Dict::getDictName, category)
                .eq(Dict::getEnabled, 1));
        if (c == null || c == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的知识分类，请从字典中选择");
        }
    }

    private void log(Long operatorId, String operation, String detail) {
        OperationLog log = new OperationLog();
        log.setOperatorId(operatorId);
        log.setOperation(operation);
        log.setDetail(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail);
        operationLogMapper.insert(log);
    }

    private static String roleText(String role) {
        if ("admin".equals(role)) return "管理员";
        if ("therapist".equals(role)) return "康复师";
        if ("patient".equals(role)) return "患者";
        return role == null ? "" : role;
    }

    private static String auditText(String status) {
        if ("approved".equals(status)) return "已通过";
        if ("rejected".equals(status)) return "已驳回";
        if ("pending".equals(status)) return "待审核";
        return status == null ? "" : status;
    }

    private static long count(Long v) {
        return v == null ? 0L : v;
    }
}
