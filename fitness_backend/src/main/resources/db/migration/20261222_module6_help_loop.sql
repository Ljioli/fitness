-- ============================================================
-- 模块6：求助、沟通与指导建议统一入口（MySQL 8.0）
-- 目标：
--   1. 求助申请状态机收敛为 pending / serving / completed / rejected / withdrawn；
--      遗留 accepted 统一迁移为 serving（保留 accepted_at 作为受理时间），不再出现无法解释的 accepted；
--   2. t_help_request 增加 request_type（问题类型）、urgency（紧急程度）、risk_alert_id（关联风险预警）、
--      summary_id（关联阶段总结）、withdrawn_at（撤回时间）；撤回改为状态标记并保留申请与授权记录用于审计；
--   3. t_authorization 增加 revoked_at（撤销时间）实现“撤销不物理删除、重新授权复用原行”；
--      清理同申请同类型重复行后增加唯一键 (request_id, auth_type)；
--   4. t_guidance 增加 version_no（版本号），历史版本保留；已有同申请多行按 id 顺序回填版本号；
--      增加唯一键 (request_id, version_no)；
--   5. 增加聊天未读数查询辅助索引；
--   6. 可重复执行，不删除既有表与业务数据，不要求重新执行 init.sql。
-- 字段说明：
--   request_type   问题类型：training_question/discomfort_worsening/plan_adjustment/followup_consultation/other
--   urgency        紧急程度：normal/urgent/emergency
--   risk_alert_id  关联风险预警ID（一键求助时写入；历史数据按 t_risk_alert.help_request_id 回填）
--   summary_id     关联阶段总结ID（可选，需同时授权 ai_summary）
--   withdrawn_at   撤回时间；仅状态为 withdrawn 的记录有值
--   revoked_at     授权撤销时间；为空表示当前有效授权
--   version_no     指导建议版本号，同一申请从 1 递增
-- 兼容说明：
--   - 迁移后不再有 accepted 状态；旧数据 accepted → serving，accepted_at 为空时用 updated_at 回填；
--   - 已撤回（withdrawn）申请保留授权记录，患者端列表默认隐藏，可通过 includeWithdrawn=true 查询；
--   - 迁移前被物理删除的旧授权记录无法恢复，仅对迁移后撤销保留 revoked_at 审计。
-- 执行方式：先备份数据库，再执行 mysql --default-character-set=utf8mb4 -u root -p < 本文件
-- ============================================================

USE fitness;

-- ---------- 1. t_help_request 补充字段（可重复执行） ----------
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_help_request' AND COLUMN_NAME = 'request_type');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_help_request ADD COLUMN request_type VARCHAR(30) NOT NULL DEFAULT ''other'' COMMENT ''问题类型：training_question/discomfort_worsening/plan_adjustment/followup_consultation/other'' AFTER description',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_help_request' AND COLUMN_NAME = 'urgency');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_help_request ADD COLUMN urgency VARCHAR(20) NOT NULL DEFAULT ''normal'' COMMENT ''紧急程度：normal普通/urgent较急/emergency紧急'' AFTER request_type',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_help_request' AND COLUMN_NAME = 'risk_alert_id');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_help_request ADD COLUMN risk_alert_id BIGINT DEFAULT NULL COMMENT ''关联风险预警ID（一键求助）'' AFTER urgency',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_help_request' AND COLUMN_NAME = 'summary_id');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_help_request ADD COLUMN summary_id BIGINT DEFAULT NULL COMMENT ''关联阶段总结ID（可选，需同时授权 ai_summary）'' AFTER risk_alert_id',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_help_request' AND COLUMN_NAME = 'withdrawn_at');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_help_request ADD COLUMN withdrawn_at DATETIME DEFAULT NULL COMMENT ''撤回时间（状态 withdrawn 时记录，用于审计）'' AFTER completed_at',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

ALTER TABLE t_help_request MODIFY COLUMN status VARCHAR(20) NOT NULL DEFAULT 'pending'
  COMMENT '状态：pending待处理/serving服务中/completed已完成/rejected已拒绝/withdrawn已撤回';

-- ---------- 2. 状态机迁移与字段回填 ----------
UPDATE t_help_request
SET accepted_at = COALESCE(accepted_at, updated_at)
WHERE status = 'accepted' AND accepted_at IS NULL;

UPDATE t_help_request
SET status = 'serving'
WHERE status = 'accepted';

UPDATE t_help_request
SET request_type = 'other'
WHERE request_type IS NULL OR request_type = '';

UPDATE t_help_request
SET urgency = 'normal'
WHERE urgency IS NULL OR urgency = '';

UPDATE t_help_request r
JOIN t_risk_alert a ON a.help_request_id = r.id
SET r.risk_alert_id = a.id
WHERE r.risk_alert_id IS NULL;

-- 撤回记录补齐撤回时间（旧版本撤回会物理删除，此处仅兼容可能存在的历史标记行）
UPDATE t_help_request
SET withdrawn_at = COALESCE(withdrawn_at, updated_at)
WHERE status = 'withdrawn' AND withdrawn_at IS NULL;

-- 求助状态/关联索引
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_help_request' AND INDEX_NAME = 'idx_hr_risk_alert');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_help_request ADD INDEX idx_hr_risk_alert (risk_alert_id)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_help_request' AND INDEX_NAME = 'idx_hr_summary');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_help_request ADD INDEX idx_hr_summary (summary_id)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 3. t_authorization 撤销审计字段 ----------
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_authorization' AND COLUMN_NAME = 'revoked_at');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_authorization ADD COLUMN revoked_at DATETIME DEFAULT NULL COMMENT ''撤销时间；为空表示当前有效授权，撤销不物理删除'' AFTER auth_type',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 清理同申请同类型重复行（保留 id 最小的一条），保证重新授权复用原行且唯一键可建立
DELETE a1 FROM t_authorization a1
JOIN t_authorization a2
  ON a1.request_id = a2.request_id
 AND a1.auth_type = a2.auth_type
 AND a1.id > a2.id;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_authorization' AND INDEX_NAME = 'uk_auth_request_type');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_authorization ADD UNIQUE KEY uk_auth_request_type (request_id, auth_type)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 4. t_guidance 版本号与历史保留 ----------
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_guidance' AND COLUMN_NAME = 'version_no');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_guidance ADD COLUMN version_no INT NOT NULL DEFAULT 1 COMMENT ''版本号：同一申请从1递增，每次保存新增一行'' AFTER therapist_id',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 按 id 顺序为同一申请的历史建议回填递增版本号（可重复执行，结果幂等）
UPDATE t_guidance g
JOIN (
  SELECT id, ROW_NUMBER() OVER (PARTITION BY request_id ORDER BY id) AS rn
  FROM t_guidance
) x ON x.id = g.id
SET g.version_no = x.rn;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_guidance' AND INDEX_NAME = 'uk_guidance_request_version');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_guidance ADD UNIQUE KEY uk_guidance_request_version (request_id, version_no)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 5. 聊天未读查询辅助索引 ----------
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_chat_message' AND INDEX_NAME = 'idx_msg_unread');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_chat_message ADD INDEX idx_msg_unread (session_id, sender_role, is_read)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 6. 校验查询（只读，可单独执行） ----------
-- SELECT status, COUNT(*) AS cnt FROM t_help_request GROUP BY status;
-- SELECT id, patient_id, therapist_id, request_type, urgency, risk_alert_id, summary_id, status, withdrawn_at
--   FROM t_help_request ORDER BY id;
-- SELECT request_id, auth_type, revoked_at FROM t_authorization ORDER BY request_id, id;
-- SELECT request_id, version_no, id, created_at FROM t_guidance ORDER BY request_id, version_no;
