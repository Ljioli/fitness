-- ============================================================
-- 基于RAG的运动康复辅助系统 —— 数据库初始化脚本
-- MySQL 8.0 / utf8mb4
-- 对应《数据库设计说明书》22 张表（模块4新增 t_risk_alert 风险预警表；本次新增 t_therapist_credential 康复师证件材料表）
-- 密码统一为 123456，BCrypt(10轮) 哈希：
-- $2a$10$JJM6RqP8YKsRJP8qbWn0LOv2B2YGJy7UUDw9DncA9E5AF/2GfsKna
-- ============================================================

CREATE DATABASE IF NOT EXISTS fitness
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE fitness;

SET FOREIGN_KEY_CHECKS = 0;

-- ---------- 4.1 用户表 ----------
DROP TABLE IF EXISTS t_user;
CREATE TABLE t_user (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  username     VARCHAR(50)  NOT NULL COMMENT '登录账号',
  password     VARCHAR(255) NOT NULL COMMENT '密码(BCrypt)',
  real_name    VARCHAR(50)  DEFAULT NULL COMMENT '真实姓名',
  phone        VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
  avatar_url   VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
  role         VARCHAR(20)  NOT NULL COMMENT '角色：patient/therapist/admin',
  enabled      TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '启用状态：0禁用 1启用',
  first_login  TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否首登改密：0否 1是',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username),
  KEY idx_user_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表(三角色统一账号)';

-- ---------- 4.2 患者档案表 ----------
DROP TABLE IF EXISTS t_patient;
CREATE TABLE t_patient (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '档案ID',
  user_id        BIGINT       NOT NULL COMMENT '关联用户ID',
  gender         VARCHAR(10)  DEFAULT NULL COMMENT '性别',
  birth_date     DATE         DEFAULT NULL COMMENT '出生日期',
  height         DECIMAL(5,2) DEFAULT NULL COMMENT '身高(cm)',
  weight         DECIMAL(5,2) DEFAULT NULL COMMENT '体重(kg)',
  medical_history VARCHAR(500) DEFAULT NULL COMMENT '既往病史',
  injury_part    VARCHAR(50)  DEFAULT NULL COMMENT '受伤部位字典编码',
  injury_type    VARCHAR(100) DEFAULT NULL COMMENT '损伤/诊断名称',
  injury_date    DATE         DEFAULT NULL COMMENT '受伤日期',
  surgery_date   DATE         DEFAULT NULL COMMENT '手术日期',
  rehab_stage    VARCHAR(30)  DEFAULT NULL COMMENT '康复阶段字典编码',
  rehab_goal     VARCHAR(500) DEFAULT NULL COMMENT '康复目标',
  contraindications VARCHAR(500) DEFAULT NULL COMMENT '禁忌事项',
  current_symptoms VARCHAR(500) DEFAULT NULL COMMENT '当前主要症状',
  allergy_history VARCHAR(255) DEFAULT NULL COMMENT '过敏史',
  profile_completed TINYINT   NOT NULL DEFAULT 0 COMMENT '档案是否完善：0否 1是',
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_patient_user (user_id),
  CONSTRAINT fk_patient_user FOREIGN KEY (user_id) REFERENCES t_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='患者档案表';

-- ---------- 4.3 康复师档案表 ----------
DROP TABLE IF EXISTS t_therapist_credential;
DROP TABLE IF EXISTS t_therapist;
CREATE TABLE t_therapist (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '档案ID',
  user_id        BIGINT       NOT NULL COMMENT '关联用户ID',
  specialty      VARCHAR(100) DEFAULT NULL COMMENT '专业方向(用于标签匹配推荐)',
  title          VARCHAR(50)  DEFAULT NULL COMMENT '职称',
  institution    VARCHAR(100) DEFAULT NULL COMMENT '所在机构',
  years_of_experience INT    DEFAULT NULL COMMENT '从业年限',
  introduction   VARCHAR(1000) DEFAULT NULL COMMENT '个人简介',
  certificate_url VARCHAR(255) DEFAULT NULL COMMENT '资质证明附件URL',
  audit_status   VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT '审核状态：pending/approved/rejected',
  audit_remark   VARCHAR(500) DEFAULT NULL COMMENT '审核意见',
  auditor_id     BIGINT       DEFAULT NULL COMMENT '审核人用户ID',
  audited_at     DATETIME     DEFAULT NULL COMMENT '审核时间',
  source         VARCHAR(20)  NOT NULL DEFAULT 'self_register' COMMENT '来源：self_register/admin_created',
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_therapist_user (user_id),
  KEY idx_therapist_audit (audit_status),
  CONSTRAINT fk_therapist_user FOREIGN KEY (user_id) REFERENCES t_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='康复师档案表';

-- ---------- 4.3.1 康复师证件材料表（注册证件上传） ----------
CREATE TABLE t_therapist_credential (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '证件ID',
  therapist_id    BIGINT       NOT NULL COMMENT '康复师档案ID',
  credential_type VARCHAR(50)  NOT NULL COMMENT '证件类型',
  credential_no   VARCHAR(100) NOT NULL COMMENT '证件编号',
  issuer          VARCHAR(100) NOT NULL COMMENT '发证机构',
  valid_until     DATE         DEFAULT NULL COMMENT '有效期（选填）',
  stored_name     VARCHAR(100) NOT NULL COMMENT '受控存储随机文件名（不含路径）',
  original_name   VARCHAR(255) DEFAULT NULL COMMENT '原始文件名（仅展示）',
  file_size       BIGINT       DEFAULT NULL COMMENT '文件大小（字节）',
  content_type    VARCHAR(100) DEFAULT NULL COMMENT '文件MIME类型',
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_tc_therapist (therapist_id),
  CONSTRAINT fk_tc_therapist FOREIGN KEY (therapist_id) REFERENCES t_therapist(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='康复师证件材料表';

-- ---------- 4.4 求助申请表 ----------
DROP TABLE IF EXISTS t_help_request;
CREATE TABLE t_help_request (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '申请ID',
  patient_id    BIGINT       NOT NULL COMMENT '患者ID',
  therapist_id  BIGINT       NOT NULL COMMENT '康复师ID',
  description   VARCHAR(1000) NOT NULL COMMENT '求助描述',
  request_type  VARCHAR(30)  NOT NULL DEFAULT 'other' COMMENT '问题类型：training_question/discomfort_worsening/plan_adjustment/followup_consultation/other',
  urgency       VARCHAR(20)  NOT NULL DEFAULT 'normal' COMMENT '紧急程度：normal普通/urgent较急/emergency紧急',
  risk_alert_id BIGINT       DEFAULT NULL COMMENT '关联风险预警ID（一键求助）',
  summary_id    BIGINT       DEFAULT NULL COMMENT '关联阶段总结ID（可选，需同时授权 ai_summary）',
  status        VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT '状态：pending待处理/serving服务中/completed已完成/rejected已拒绝/withdrawn已撤回',
  reject_reason VARCHAR(500) DEFAULT NULL COMMENT '拒绝原因(选填)',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间(授权时间边界基准)',
  accepted_at   DATETIME     DEFAULT NULL COMMENT '受理时间',
  completed_at  DATETIME     DEFAULT NULL COMMENT '完成时间',
  withdrawn_at  DATETIME     DEFAULT NULL COMMENT '撤回时间（状态 withdrawn 时记录，用于审计）',
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_hr_patient (patient_id),
  KEY idx_hr_therapist (therapist_id),
  KEY idx_hr_status (status),
  KEY idx_hr_risk_alert (risk_alert_id),
  KEY idx_hr_summary (summary_id),
  CONSTRAINT fk_hr_patient FOREIGN KEY (patient_id) REFERENCES t_patient(id),
  CONSTRAINT fk_hr_therapist FOREIGN KEY (therapist_id) REFERENCES t_therapist(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='求助申请表(5态)';

-- ---------- 4.5 授权记录表 ----------
DROP TABLE IF EXISTS t_authorization;
CREATE TABLE t_authorization (
  id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '授权ID',
  request_id BIGINT      NOT NULL COMMENT '申请ID(授权绑定申请)',
  auth_type  VARCHAR(30) NOT NULL COMMENT '授权类型：basic/exercise/discomfort/ai_summary',
  revoked_at DATETIME    DEFAULT NULL COMMENT '撤销时间；为空表示当前有效授权，撤销不物理删除',
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_auth_request_type (request_id, auth_type),
  KEY idx_auth_request (request_id),
  CONSTRAINT fk_auth_request FOREIGN KEY (request_id) REFERENCES t_help_request(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='授权记录表(绑定具体申请，撤销保留审计)';

-- ---------- 4.6 聊天会话表 ----------
-- 模块6修复（20261223_module6_fix.sql）：初始化直接建表即含 uk_session_request(request_id)；
-- 已有库迁移时先合并重复会话并迁移消息，再建立同一唯一键，保证受理并发不会产生重复会话。
DROP TABLE IF EXISTS t_chat_session;
CREATE TABLE t_chat_session (
  id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '会话ID',
  request_id   BIGINT      NOT NULL COMMENT '申请ID(唯一)',
  patient_id   BIGINT      NOT NULL COMMENT '患者ID',
  therapist_id BIGINT      NOT NULL COMMENT '康复师ID',
  status       VARCHAR(20) NOT NULL DEFAULT 'active' COMMENT '会话状态：active/read_only',
  created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  closed_at    DATETIME    DEFAULT NULL COMMENT '关闭时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_session_request (request_id),
  CONSTRAINT fk_session_request FOREIGN KEY (request_id) REFERENCES t_help_request(id),
  CONSTRAINT fk_session_patient FOREIGN KEY (patient_id) REFERENCES t_patient(id),
  CONSTRAINT fk_session_therapist FOREIGN KEY (therapist_id) REFERENCES t_therapist(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天会话表';

-- ---------- 4.7 聊天消息表 ----------
DROP TABLE IF EXISTS t_chat_message;
CREATE TABLE t_chat_message (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  session_id  BIGINT       NOT NULL COMMENT '会话ID',
  sender_id   BIGINT       NOT NULL COMMENT '发送者用户ID',
  sender_role VARCHAR(20)  NOT NULL COMMENT '发送角色：patient/therapist',
  content     VARCHAR(1000) NOT NULL COMMENT '消息内容',
  msg_type    VARCHAR(20)  NOT NULL DEFAULT 'text' COMMENT '类型：text/image',
  is_read     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否已读（0未读 1已读）',
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
  PRIMARY KEY (id),
  KEY idx_msg_session (session_id, created_at),
  KEY idx_msg_unread (session_id, sender_role, is_read),
  CONSTRAINT fk_msg_session FOREIGN KEY (session_id) REFERENCES t_chat_session(id),
  CONSTRAINT fk_msg_sender FOREIGN KEY (sender_id) REFERENCES t_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天消息表';

-- ---------- 4.8 运动记录表 ----------
DROP TABLE IF EXISTS t_exercise_record;
CREATE TABLE t_exercise_record (
  id                BIGINT      NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  patient_id        BIGINT      NOT NULL COMMENT '患者ID',
  exercise_code     VARCHAR(50) DEFAULT NULL COMMENT '运动项目字典编码(exercise_item)',
  exercise_type     VARCHAR(50) NOT NULL COMMENT '运动项目中文名/其他补充说明',
  exercise_date     DATE        NOT NULL COMMENT '运动日期',
  duration          INT         DEFAULT NULL COMMENT '运动时长(分钟)',
  sets              INT         DEFAULT NULL COMMENT '组数',
  reps              INT         DEFAULT NULL COMMENT '每组次数',
  intensity         VARCHAR(20) DEFAULT NULL COMMENT '运动强度编码：low/medium/high',
  rpe               INT         DEFAULT NULL COMMENT '主观疲劳度(1-10)',
  pain_before       INT         DEFAULT NULL COMMENT '训练前疼痛评分(0-10)',
  pain_after        INT         DEFAULT NULL COMMENT '训练后疼痛评分(0-10)',
  completion_status VARCHAR(20) DEFAULT NULL COMMENT '完成情况编码：completed/partial/stopped',
  stop_reason       VARCHAR(500) DEFAULT NULL COMMENT '未完成或中途停止原因',
  remark            VARCHAR(500) DEFAULT NULL COMMENT '备注',
  created_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted           TINYINT     NOT NULL DEFAULT 0 COMMENT '软删除标记：0未删除 1已删除',
  PRIMARY KEY (id),
  KEY idx_ex_patient_date (patient_id, exercise_date),
  KEY idx_ex_patient_date_del (patient_id, exercise_date, deleted),
  CONSTRAINT fk_ex_patient FOREIGN KEY (patient_id) REFERENCES t_patient(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运动记录表';

-- ---------- 4.9 不适记录表 ----------
DROP TABLE IF EXISTS t_discomfort_record;
CREATE TABLE t_discomfort_record (
  id                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  patient_id         BIGINT       NOT NULL COMMENT '患者ID',
  exercise_record_id BIGINT       DEFAULT NULL COMMENT '关联运动记录ID，空表示独立不适记录',
  body_part          VARCHAR(50)  NOT NULL COMMENT '不适部位中文展示/其他补充说明',
  body_part_code     VARCHAR(50)  DEFAULT NULL COMMENT '不适部位字典编码(复用 injury_part)',
  symptom_type       VARCHAR(30)  DEFAULT NULL COMMENT '症状类型编码(symptom_type)',
  pain_score         INT          DEFAULT NULL COMMENT '疼痛评分(0-10)',
  duration_minutes   INT          DEFAULT NULL COMMENT '持续时间(分钟)',
  trigger_scene      VARCHAR(30)  DEFAULT NULL COMMENT '触发场景编码(trigger_scene)',
  description        VARCHAR(1000) DEFAULT NULL COMMENT '具体描述',
  occur_time         DATETIME     DEFAULT NULL COMMENT '发生时间',
  severity           VARCHAR(20)  DEFAULT NULL COMMENT '严重程度编码：mild/moderate/severe',
  source             VARCHAR(20)  NOT NULL DEFAULT 'manual' COMMENT '来源：manual/ai_confirmed',
  remark             VARCHAR(500) DEFAULT NULL COMMENT '备注',
  created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted            TINYINT      NOT NULL DEFAULT 0 COMMENT '软删除标记：0未删除 1已删除',
  PRIMARY KEY (id),
  KEY idx_dis_patient_time (patient_id, occur_time),
  KEY idx_dis_exercise (exercise_record_id),
  KEY idx_dis_patient_time_del (patient_id, occur_time, deleted),
  CONSTRAINT fk_dis_patient FOREIGN KEY (patient_id) REFERENCES t_patient(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='不适记录表';

-- ---------- 4.10 指导建议表 ----------
DROP TABLE IF EXISTS t_guidance;
CREATE TABLE t_guidance (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '建议ID',
  request_id   BIGINT       NOT NULL COMMENT '申请ID',
  therapist_id BIGINT       NOT NULL COMMENT '康复师ID',
  version_no   INT          NOT NULL DEFAULT 1 COMMENT '版本号：同一申请从1递增，每次保存新增一行',
  content      VARCHAR(2000) NOT NULL COMMENT '建议内容',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_guidance_request_version (request_id, version_no),
  KEY idx_gui_request (request_id),
  CONSTRAINT fk_gui_request FOREIGN KEY (request_id) REFERENCES t_help_request(id),
  CONSTRAINT fk_gui_therapist FOREIGN KEY (therapist_id) REFERENCES t_therapist(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='指导建议表';

-- ---------- 4.11 AI咨询会话表 ----------
DROP TABLE IF EXISTS t_ai_session;
CREATE TABLE t_ai_session (
  id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '会话ID',
  patient_id BIGINT      NOT NULL COMMENT '患者ID',
  title      VARCHAR(100) DEFAULT NULL COMMENT '会话标题',
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_ais_patient (patient_id),
  CONSTRAINT fk_ais_patient FOREIGN KEY (patient_id) REFERENCES t_patient(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI咨询会话表';

-- ---------- 4.12 AI咨询消息表 ----------
DROP TABLE IF EXISTS t_ai_message;
CREATE TABLE t_ai_message (
  id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  session_id BIGINT       NOT NULL COMMENT '会话ID',
  role       VARCHAR(20)  NOT NULL COMMENT '角色：user/assistant',
  content    VARCHAR(4000) NOT NULL COMMENT '消息内容',
  sources    VARCHAR(2000) DEFAULT NULL COMMENT '引用知识来源(片段ID JSON)',
  risk_level VARCHAR(20)  NOT NULL DEFAULT 'low' COMMENT '风险等级：low/medium/high',
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_aim_session (session_id, created_at),
  CONSTRAINT fk_aim_session FOREIGN KEY (session_id) REFERENCES t_ai_session(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI咨询消息表';

-- ---------- 4.13 症状提取表 ----------
DROP TABLE IF EXISTS t_symptom;
CREATE TABLE t_symptom (
  id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '提取ID',
  patient_id    BIGINT      NOT NULL COMMENT '患者ID',
  session_id    BIGINT      DEFAULT NULL COMMENT '会话ID',
  body_part     VARCHAR(50) DEFAULT NULL COMMENT '症状部位',
  symptom_desc  VARCHAR(500) DEFAULT NULL COMMENT '症状描述',
  duration_desc VARCHAR(100) DEFAULT NULL COMMENT '持续时间描述',
  confirmed     TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '是否已确认存为不适记录',
  created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_sym_patient (patient_id),
  CONSTRAINT fk_sym_patient FOREIGN KEY (patient_id) REFERENCES t_patient(id),
  CONSTRAINT fk_sym_session FOREIGN KEY (session_id) REFERENCES t_ai_session(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='症状提取表';

-- ---------- 4.14 阶段总结表 ----------
DROP TABLE IF EXISTS t_stage_summary;
CREATE TABLE t_stage_summary (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '总结ID',
  patient_id     BIGINT       NOT NULL COMMENT '患者ID',
  period_start   DATE         DEFAULT NULL COMMENT '统计周期开始',
  period_end     DATE         DEFAULT NULL COMMENT '统计周期结束',
  period_days    INT          DEFAULT NULL COMMENT '统计周期天数（7/14/30）',
  content        VARCHAR(4000) NOT NULL COMMENT '总结内容',
  data_basis     VARCHAR(1000) DEFAULT NULL COMMENT '数据依据说明',
  risk_level     VARCHAR(20)  DEFAULT NULL COMMENT '本周期最高风险等级：none/low/medium/high',
  metrics_json   MEDIUMTEXT   DEFAULT NULL COMMENT '结构化指标 JSON（数据库统计，未使用大模型）',
  record_count   INT          DEFAULT NULL COMMENT '本周期有效康复记录数（运动+不适，排除软删除）',
  generated_type VARCHAR(20)  DEFAULT NULL COMMENT '生成方式：rule（规则统计）/legacy（旧版总结）',
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间(重复生成时保留)',
  updated_at     DATETIME     DEFAULT NULL COMMENT '最近一次重新生成/更新时间',
  status         VARCHAR(20)  NOT NULL DEFAULT 'active' COMMENT '状态：active有效 / expired已过期（同周期有效记录不足3条时标记，不再展示）',
  expired_at     DATETIME     DEFAULT NULL COMMENT '标记过期时间（同周期重新生成有效总结时清空）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_sum_patient_period (patient_id, period_start, period_end),
  KEY idx_sum_patient (patient_id, created_at),
  KEY idx_sum_patient_period_days (patient_id, period_days, period_end),
  CONSTRAINT fk_sum_patient FOREIGN KEY (patient_id) REFERENCES t_patient(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='阶段总结表(同患者同周期唯一，重复生成更新原记录)';

-- ---------- 4.15 知识文档表 ----------
DROP TABLE IF EXISTS t_knowledge_doc;
CREATE TABLE t_knowledge_doc (
  id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '文档ID',
  title             VARCHAR(200) NOT NULL COMMENT '文档标题',
  category          VARCHAR(50)  DEFAULT NULL COMMENT '知识分类',
  body_part         VARCHAR(50)  DEFAULT NULL COMMENT '适用部位字典编码(injury_part)',
  injury_type       VARCHAR(100) DEFAULT NULL COMMENT '损伤类型',
  rehab_stage       VARCHAR(30)  DEFAULT NULL COMMENT '康复阶段字典编码(rehab_stage)',
  tags              VARCHAR(500) DEFAULT NULL COMMENT '标签，英文逗号分隔',
  description       VARCHAR(500) DEFAULT NULL COMMENT '文档描述',
  content           MEDIUMTEXT   DEFAULT NULL COMMENT '知识正文',
  source            VARCHAR(200) DEFAULT NULL COMMENT '来源',
  contraindications VARCHAR(1000) DEFAULT NULL COMMENT '禁忌与注意事项',
  file_url          VARCHAR(255) DEFAULT NULL COMMENT '文档文件URL',
  process_status    VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT '处理状态：pending/processing/success/failed',
  failure_reason    VARCHAR(500) DEFAULT NULL COMMENT '处理失败原因（仅管理员可见）',
  enabled           TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否启用：0停用 1启用（仅处理完成且正文非空可启用）',
  created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_kd_status (process_status),
  KEY idx_kd_visible (enabled, process_status),
  KEY idx_kd_category (category),
  KEY idx_kd_body_part (body_part),
  KEY idx_kd_stage (rehab_stage),
  CONSTRAINT chk_kd_process_status CHECK (process_status IN ('pending', 'processing', 'success', 'failed'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识文档表';

-- ---------- 4.16 知识片段表 ----------
DROP TABLE IF EXISTS t_knowledge_chunk;
CREATE TABLE t_knowledge_chunk (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '片段ID',
  doc_id       BIGINT       NOT NULL COMMENT '文档ID',
  chunk_index  INT          NOT NULL COMMENT '片段序号',
  content      VARCHAR(4000) NOT NULL COMMENT '片段正文',
  vector_id    VARCHAR(100) DEFAULT NULL COMMENT 'Chroma向量ID',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_kc_doc (doc_id, chunk_index),
  CONSTRAINT fk_kc_doc FOREIGN KEY (doc_id) REFERENCES t_knowledge_doc(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识片段表';

-- ---------- 4.17 字典表 ----------
DROP TABLE IF EXISTS t_dict;
CREATE TABLE t_dict (
  id        BIGINT      NOT NULL AUTO_INCREMENT COMMENT '字典ID',
  dict_type VARCHAR(50) NOT NULL COMMENT '字典类型：specialty/knowledge_category/injury_part/rehab_stage',
  dict_code VARCHAR(50) NOT NULL COMMENT '字典编码',
  dict_name VARCHAR(100) NOT NULL COMMENT '字典名称',
  sort      INT         NOT NULL DEFAULT 0 COMMENT '显示顺序',
  enabled   TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '是否启用',
  PRIMARY KEY (id),
  UNIQUE KEY uk_dict (dict_type, dict_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='基础字典表';

-- ---------- 4.18 操作日志表 ----------
DROP TABLE IF EXISTS t_operation_log;
CREATE TABLE t_operation_log (
  id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  operator_id BIGINT      DEFAULT NULL COMMENT '操作人用户ID',
  operation   VARCHAR(100) NOT NULL COMMENT '操作类型',
  detail      VARCHAR(500) DEFAULT NULL COMMENT '操作详情',
  created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (id),
  KEY idx_ol_time (created_at),
  CONSTRAINT fk_ol_operator FOREIGN KEY (operator_id) REFERENCES t_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

-- ---------- 4.19 AI调用日志表 ----------
DROP TABLE IF EXISTS t_ai_call_log;
CREATE TABLE t_ai_call_log (
  id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  user_id    BIGINT      DEFAULT NULL COMMENT '调用用户ID',
  call_type  VARCHAR(30) NOT NULL COMMENT '调用类型：qa/extract/summary/recommend',
  status     VARCHAR(20) NOT NULL COMMENT '调用状态：success/failed',
  error_msg  VARCHAR(500) DEFAULT NULL COMMENT '错误信息',
  cost_ms    INT         DEFAULT NULL COMMENT '耗时(ms)',
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '调用时间',
  PRIMARY KEY (id),
  KEY idx_acl_time (created_at),
  CONSTRAINT fk_acl_user FOREIGN KEY (user_id) REFERENCES t_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI调用日志表(不含原始对话)';

-- ---------- 4.20 公告表 ----------
DROP TABLE IF EXISTS t_notice;
CREATE TABLE t_notice (
  id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '公告ID',
  title      VARCHAR(200) NOT NULL COMMENT '公告标题',
  content    VARCHAR(4000) DEFAULT NULL COMMENT '公告正文',
  enabled    TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否发布',
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统公告表';

-- ---------- 4.21 风险预警表（模块4） ----------
DROP TABLE IF EXISTS t_risk_alert;
CREATE TABLE t_risk_alert (
  id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '预警ID',
  patient_id      BIGINT        NOT NULL COMMENT '患者ID',
  source_type     VARCHAR(20)   NOT NULL COMMENT '来源记录类型：exercise/discomfort',
  source_id       BIGINT        NOT NULL COMMENT '来源记录ID',
  risk_level      VARCHAR(20)   NOT NULL COMMENT '风险等级：low/medium/high',
  rule_code       VARCHAR(50)   NOT NULL COMMENT '主规则编码（模块4确定性规则）',
  message         VARCHAR(1000) NOT NULL COMMENT '规则原因说明（不构成医学诊断结论）',
  suggestion      VARCHAR(500)  NOT NULL COMMENT '下一步建议',
  status          VARCHAR(20)   NOT NULL DEFAULT 'pending' COMMENT '状态：pending/help_requested/handled/no_action/closed',
  handled_by      BIGINT        DEFAULT NULL COMMENT '处理人用户ID（康复师）',
  handled_at      DATETIME      DEFAULT NULL COMMENT '处理时间',
  help_request_id BIGINT        DEFAULT NULL COMMENT '一键求助关联的求助申请ID',
  handle_note     VARCHAR(500)  DEFAULT NULL COMMENT '康复师处理备注',
  source_summary  VARCHAR(1000) DEFAULT NULL COMMENT '来源记录摘要（风险历史与求助草稿带入）',
  created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '预警生成/提交时间',
  updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_risk_source (source_type, source_id),
  KEY idx_risk_patient_status (patient_id, status, risk_level),
  KEY idx_risk_status_level_time (status, risk_level, created_at),
  KEY idx_risk_help_request (help_request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='风险预警表（模块4：同一来源记录唯一）';

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================
-- 初始数据（测试账号密码均为 123456）
-- ============================================================
INSERT INTO t_user (id, username, password, real_name, phone, role, enabled, first_login) VALUES
(1, 'admin',      '$2a$10$JJM6RqP8YKsRJP8qbWn0LOv2B2YGJy7UUDw9DncA9E5AF/2GfsKna', '系统管理员', '13800000000', 'admin', 1, 0),
(2, 'patient01',  '$2a$10$JJM6RqP8YKsRJP8qbWn0LOv2B2YGJy7UUDw9DncA9E5AF/2GfsKna', '张小明',   '13800000001', 'patient', 1, 0),
(3, 'therapist01','$2a$10$JJM6RqP8YKsRJP8qbWn0LOv2B2YGJy7UUDw9DncA9E5AF/2GfsKna', '李康复',   '13800000002', 'therapist', 1, 0),
(4, 'therapist02','$2a$10$JJM6RqP8YKsRJP8qbWn0LOv2B2YGJy7UUDw9DncA9E5AF/2GfsKna', '王治疗',   '13800000003', 'therapist', 1, 1);

INSERT INTO t_patient (id, user_id, gender, birth_date, height, weight, medical_history,
  injury_part, injury_type, injury_date, surgery_date, rehab_stage,
  rehab_goal, contraindications, current_symptoms, allergy_history, profile_completed) VALUES
(1, 2, '男', '2000-05-12', 175.00, 70.00, '无',
  'knee', '前交叉韧带重建术后', CURDATE() - INTERVAL 75 DAY, CURDATE() - INTERVAL 33 DAY, 'recovery',
  '恢复日常行走与上下楼梯，逐步重返慢跑', '避免深蹲超过90度、避免急停急转及负重跳跃',
  '训练后右膝偶有轻微酸胀，休息后缓解', '无已知药物过敏', 1);

INSERT INTO t_therapist (id, user_id, specialty, title, introduction, audit_status, source) VALUES
(1, 3, '运动损伤康复', '主管康复师', '专注膝关节、踝关节运动损伤康复评估与训练指导。', 'approved', 'self_register'),
(2, 4, '脊柱与体态康复', '康复治疗师', '颈腰椎体态评估与运动康复指导。', 'approved', 'admin_created');

INSERT INTO t_dict (dict_type, dict_code, dict_name, sort) VALUES
('specialty', 'sport_injury', '运动损伤康复', 1),
('specialty', 'spine',        '脊柱与体态康复', 2),
('specialty', 'post_op',      '术后康复', 3),
('knowledge_category', 'knee',   '膝关节康复', 1),
('knowledge_category', 'ankle',  '踝关节康复', 2),
('knowledge_category', 'general','康复常识', 3),
('knowledge_category', 'shoulder', '肩关节康复', 4),
('knowledge_category', 'lumbar',   '腰部康复', 5),
('knowledge_category', 'cervical', '颈部康复', 6),
('knowledge_category', 'elbow',    '肘关节康复', 7),
('knowledge_category', 'hip',      '髋关节康复', 8),
('injury_part', 'knee',      '膝关节',   1),
('injury_part', 'ankle',     '踝关节',   2),
('injury_part', 'shoulder',  '肩关节',   3),
('injury_part', 'lumbar',    '腰部',     4),
('injury_part', 'cervical',  '颈部',     5),
('injury_part', 'elbow',     '肘关节',   6),
('injury_part', 'hip',       '髋关节',   7),
('injury_part', 'other',     '其他部位', 8),
('rehab_stage', 'acute',         '急性期',     1),
('rehab_stage', 'recovery',      '恢复期',     2),
('rehab_stage', 'strengthening', '强化期',     3),
('rehab_stage', 'return_sport',  '重返运动期', 4),
('intensity', 'low',       '低强度',   1),
('intensity', 'medium',    '中等强度', 2),
('intensity', 'high',      '高强度',   3),
('completion_status', 'completed', '已完成',   1),
('completion_status', 'partial',   '部分完成', 2),
('completion_status', 'stopped',   '中途停止', 3),
('severity', 'mild',     '轻度', 1),
('severity', 'moderate', '中度', 2),
('severity', 'severe',   '重度', 3),
('exercise_item', 'knee_flexion_extension', '膝关节屈伸练习', 1),
('exercise_item', 'quadriceps_training',    '股四头肌训练',   2),
('exercise_item', 'hamstring_stretch',      '腘绳肌拉伸',     3),
('exercise_item', 'wall_squat',             '靠墙静蹲',       4),
('exercise_item', 'balance_training',       '平衡训练',       5),
('exercise_item', 'brisk_walking',          '快走',           6),
('exercise_item', 'jogging',                '慢跑',           7),
('exercise_item', 'swimming',               '游泳',           8),
('exercise_item', 'cycling',                '骑行',           9),
('exercise_item', 'other',                  '其他运动',       10),
('symptom_type', 'pain',        '疼痛',     1),
('symptom_type', 'swelling',    '肿胀',     2),
('symptom_type', 'stiffness',   '僵硬',     3),
('symptom_type', 'weakness',    '无力',     4),
('symptom_type', 'numbness',    '麻木',     5),
('symptom_type', 'instability', '关节不稳', 6),
('symptom_type', 'clicking',    '弹响',     7),
('symptom_type', 'other',       '其他症状', 8),
('trigger_scene', 'during_exercise', '运动中',   1),
('trigger_scene', 'after_exercise',  '运动后',   2),
('trigger_scene', 'daily_activity',  '日常活动', 3),
('trigger_scene', 'sleep',           '睡眠中',   4),
('trigger_scene', 'other',           '其他场景', 5);

INSERT INTO t_notice (title, content, enabled) VALUES
('系统使用说明', '本系统为运动康复辅助工具，AI生成内容仅供康复知识参考，不构成医疗诊断。如有严重不适请及时联系专业康复师或就医。', 1);

-- 演示用康复记录（便于登录后看到数据；编码与字典口径一致）
INSERT INTO t_exercise_record
(id, patient_id, exercise_code, exercise_type, exercise_date, duration, sets, reps, intensity,
 rpe, pain_before, pain_after, completion_status, stop_reason, remark, deleted) VALUES
(1, 1, 'jogging', '慢跑', CURDATE() - INTERVAL 3 DAY, 30, NULL, NULL, 'medium',
 5, 1, 2, 'completed', NULL, '配速6分/公里', 0),
(2, 1, 'quadriceps_training', '股四头肌训练', CURDATE() - INTERVAL 1 DAY, 20, 3, 12, 'low',
 3, 0, 1, 'completed', NULL, '不负重直腿抬高', 0);

INSERT INTO t_discomfort_record
(id, patient_id, exercise_record_id, body_part, body_part_code, symptom_type, pain_score,
 duration_minutes, trigger_scene, description, occur_time, severity, source, remark, deleted) VALUES
(1, 1, 1, '右膝外侧', 'knee', 'pain', 3,
 15, 'after_exercise', '跑步后轻微酸胀，休息后缓解', NOW() - INTERVAL 2 DAY, 'mild', 'manual', NULL, 0);

-- 模块7：演示知识文档（通用康复教育内容，具体方案请遵医嘱；不接入向量库/大模型）
INSERT INTO t_knowledge_doc
  (title, category, body_part, injury_type, rehab_stage, tags, description, content, source, contraindications, file_url, process_status, failure_reason, enabled) VALUES
('膝关节前交叉韧带重建术后早期康复要点', '膝关节康复', 'knee', '前交叉韧带重建', 'acute',
 '膝关节,前交叉韧带,术后早期,消肿,关节活动度',
 '介绍术后早期消肿、关节活动度训练与股四头肌激活的注意事项',
 '一、阶段目标\n术后早期以控制肿胀与疼痛、保护修复组织、逐步恢复关节活动度和激活股四头肌为主。具体负重时间、支具使用和活动度上限需遵医嘱或由康复师评估后确定。\n\n二、训练原则\n1. 循序渐进：从无痛或轻微不适范围内的动作开始，不与其他患者比较进度。\n2. 以症状为信号：训练后疼痛或肿胀明显加重、持续到第二天未缓解时，应减少负荷并联系康复师。\n3. 规律评估：按康复师安排复查，不自行大幅增加活动度、负重或训练次数。\n\n三、常见早期练习（需在专业人员指导下进行）\n1. 踝泵：通过踝关节屈伸促进下肢循环，具体次数与频率遵医嘱。\n2. 股四头肌等长收缩：在不引起明显疼痛的前提下激活大腿前侧肌肉。\n3. 关节活动度练习：在允许范围内缓慢进行，不强行追求角度。\n\n四、需要暂停训练并及时咨询的情况\n出现突发剧烈疼痛、关节明显肿胀或发热、关节交锁或明显不稳、伤口渗液红肿等情况时，应停止自行训练，及时联系康复师或就医。',
 '示例康复教育资料（通用原则，具体方案请遵医嘱）',
 '早期避免自行深蹲超过医嘱范围、避免跑跳、急停急转和负重扭转；不擅自拆除支具或增加负重；训练后症状明显加重时暂停训练并咨询康复师。',
 NULL, 'success', NULL, 1),
('踝关节扭伤恢复期康复训练原则', '踝关节康复', 'ankle', '踝关节扭伤', 'recovery',
 '踝关节,扭伤,恢复期,平衡训练,活动度',
 '踝关节扭伤恢复期的活动度、力量与平衡训练原则及需要暂停训练的情况',
 '一、恢复期目标\n在急性肿胀和疼痛缓解后，逐步恢复踝关节活动度、周围肌肉力量和本体感觉，为恢复日常行走和运动做准备。恢复进度因人而异，需结合损伤程度和康复师评估。\n\n二、训练原则\n1. 先恢复活动度和基本力量，再逐步增加平衡与功能性训练。\n2. 训练中允许轻微酸胀，但不应出现明显疼痛、肿胀加重或关节不稳。\n3. 护具使用、负重进度和重返运动时间应遵循医生或康复师建议。\n\n三、可关注的内容\n1. 活动度：在无痛范围内缓慢练习，避免暴力牵拉。\n2. 力量：从低负荷等长收缩开始，逐步过渡到负重练习。\n3. 平衡与本体感觉：在安全环境中进行，必要时扶稳支撑物，防止跌倒。\n\n四、需要暂停并就医的情况\n扭伤后无法负重、明显畸形、快速肿胀或淤血明显，或训练中反复出现打软腿、关节不稳时，应停止训练并及时就医或咨询康复师。',
 '示例康复教育资料（通用原则，具体方案请遵医嘱）',
 '急性期明显肿胀、疼痛或无法负重时先就医评估，不自行热敷、揉搓或强行活动；恢复期避免过早进行跑跳、变向和急停急转；训练时如出现明显疼痛或关节不稳应立即停止。',
 NULL, 'success', NULL, 1),
('康复训练中的疼痛与负荷自我监测', '康复常识', NULL, NULL, NULL,
 '疼痛监测,训练负荷,热身,恢复,就医提示',
 '介绍康复训练中观察疼痛、肿胀与负荷反应的方法，以及需要及时就医的信号',
 '一、为什么需要关注疼痛与负荷\n康复训练需要足够的刺激来促进恢复，但负荷增加过快可能导致疼痛、肿胀加重或再次损伤。学会观察训练前后的身体反应，有助于与康复师沟通并调整计划。\n\n二、常用自我观察方法\n1. 训练前记录疼痛程度和关节状态，明显不适时先不训练。\n2. 训练中关注疼痛、肿胀、无力或关节不稳等信号。\n3. 训练后观察症状是否在休息后缓解；若疼痛或肿胀持续加重，应减少负荷并联系康复师。\n\n三、负荷调整原则\n1. 每次只调整一个变量，例如动作难度、次数或负重，便于判断身体反应。\n2. 增加负荷后给身体留出恢复时间，不连续多天叠加高强度训练。\n3. 训练前做好热身，训练后根据康复师建议进行放松。\n\n四、需要及时就医的情况\n突发剧烈疼痛、明显肿胀、关节变形或无法负重、胸痛气促等异常情况，应停止运动并及时就医。本文为通用康复教育内容，不能替代医生或康复师的面诊评估。',
 '示例康复教育资料（通用原则，不替代专业诊疗）',
 '存在未控制的高血压、心脏病等基础疾病时，训练前先咨询医生；训练中如出现胸痛、气促、头晕、剧烈疼痛或关节明显肿胀，应立即停止并就医；不因追求进度而忽视身体警示信号。',
 NULL, 'success', NULL, 1);

-- ============================================================
-- 建表完成校验：应返回 21
-- SELECT COUNT(*) AS table_count FROM information_schema.tables
--   WHERE table_schema='fitness' AND table_name LIKE 't\_%';
-- ============================================================
