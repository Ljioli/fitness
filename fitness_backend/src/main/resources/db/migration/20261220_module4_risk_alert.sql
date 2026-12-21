-- ============================================================
-- 模块4：风险预警增量迁移（MySQL 8.0）
-- 目标：
--   1. 新增 t_risk_alert 风险预警表（同一来源记录 source_type + source_id 唯一）；
--   2. 支持低/中/高三级风险、规则编码、原因说明、下一步建议与处理状态流转；
--   3. 可重复执行，不删除既有表/字段，不要求清空数据库或重新执行 init.sql；
--   4. 不改动 t_exercise_record / t_discomfort_record / t_help_request / t_authorization 结构。
--
-- 表字段说明：
--   patient_id       患者ID
--   source_type      来源记录类型：exercise（运动记录）/ discomfort（不适记录）
--   source_id        来源记录ID（今日打卡同时含运动与不适时，以不适记录为来源锚点，仅生成一条预警）
--   risk_level       风险等级：low / medium / high（完全由后端确定性规则计算，不使用大模型）
--   rule_code        主规则编码：LOW_RISK / HIGH_SYMPTOM_SIGN / HIGH_PAIN_SCORE / HIGH_SEVERITY /
--                    PAIN_INCREASE / CONSECUTIVE_DAYS / SAME_PART_WORSENING
--   message          规则原因说明（只陈述命中的记录规则，不构成医学诊断）
--   suggestion       下一步建议（低风险继续记录；中风险降低强度/观察/求助；高风险暂停训练/联系康复师/必要时就医）
--   status           状态：pending 待处理 / help_requested 已求助 / handled 已处理 /
--                    no_action 无需处理（低风险）/ closed 已关闭（来源记录被软删除）
--   handled_by       处理人用户ID（康复师）
--   handled_at       处理时间
--   help_request_id  一键求助关联的 t_help_request.id
--   handle_note      康复师处理备注
--   source_summary   来源记录摘要（用于风险历史与一键求助草稿自动带入）
--   created_at       预警生成/提交时间（康复师排序使用）
--   updated_at       更新时间
--
-- 旧数据映射与回溯说明：
--   - 本迁移不回填、不追溯生成旧记录的风险预警：模块3之前/旧演示记录可能缺少
--     completion_status、pain_before、pain_after 等字段，强行回溯容易误报高风险；
--   - 旧记录在患者后续“编辑并保存”时会按当前规则重新评估并生成对应预警；
--   - 旧记录在新记录台账中不显示风险标签，首页与康复师待办只展示模块4上线后
--     实际生成且未处理的中高风险预警；
--   - 模块4上线后删除/编辑记录不会物理删除预警记录：编辑时更新原预警（不新增），
--     来源记录软删除时预警状态置为 closed 保留审计痕迹。
--
-- 去重与编辑规则（由 RiskService 统一执行，唯一键 uk_risk_source 兜底）：
--   - 同一 (source_type, source_id) 只存在一条预警：重复评估/编辑更新原记录；
--   - 新建记录为低风险 -> no_action；中/高风险 -> pending；
--   - 编辑后风险等级与主规则均未变化 -> 保留原状态、处理人与求助关联，仅刷新说明与摘要；
--   - 编辑后降为低风险 -> no_action，并清空处理人/处理时间/处理备注；
--   - 编辑后仍为中/高风险但等级或主规则变化 -> 若原状态为 help_requested 则保持“已求助”，
--     其余情况重新置为 pending 并清空处理信息；
--   - 患者一键求助 -> help_requested；撤回申请或康复师拒绝 -> 回到 pending；
--     康复师直接处理预警、或关联求助完成 -> handled；来源记录被软删除 -> closed。
--
-- 执行方式：mysql --default-character-set=utf8mb4 -u root -p < 本文件
-- ============================================================

USE fitness;

-- ---------- 1. 新增风险预警表（可重复执行） ----------
CREATE TABLE IF NOT EXISTS t_risk_alert (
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

-- ---------- 2. 兜底：若表已存在但缺少唯一键/索引，则补齐（可重复执行） ----------
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_risk_alert' AND INDEX_NAME = 'uk_risk_source');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_risk_alert ADD UNIQUE KEY uk_risk_source (source_type, source_id)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_risk_alert' AND INDEX_NAME = 'idx_risk_patient_status');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_risk_alert ADD INDEX idx_risk_patient_status (patient_id, status, risk_level)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_risk_alert' AND INDEX_NAME = 'idx_risk_status_level_time');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_risk_alert ADD INDEX idx_risk_status_level_time (status, risk_level, created_at)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_risk_alert' AND INDEX_NAME = 'idx_risk_help_request');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_risk_alert ADD INDEX idx_risk_help_request (help_request_id)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 3. 校验查询（只读，可单独执行） ----------
-- SELECT COUNT(*) AS table_exists FROM information_schema.TABLES
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_risk_alert';
-- SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT
--   FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_risk_alert' ORDER BY ORDINAL_POSITION;
-- SELECT INDEX_NAME, NON_UNIQUE, GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS cols
--   FROM information_schema.STATISTICS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_risk_alert' GROUP BY INDEX_NAME, NON_UNIQUE;
-- SELECT risk_level, status, COUNT(*) AS cnt FROM t_risk_alert GROUP BY risk_level, status ORDER BY risk_level, status;
