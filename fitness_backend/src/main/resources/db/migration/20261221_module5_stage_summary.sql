-- ============================================================
-- 模块5：阶段总结增量迁移（MySQL 8.0）
-- 目标：
--   1. 扩展 t_stage_summary：周期天数、最高风险等级、结构化指标 JSON、有效记录数、生成方式、更新时间、状态与过期时间；
--   2. 同一患者同一周期（period_start + period_end）只保留一条总结，重复生成时更新原记录；
--   3. 可重复执行，不删除既有表/其他字段，不要求清空数据库或重新执行 init.sql；
--   4. 不修改其他业务表结构。
-- 字段说明：
--   period_days     统计周期天数：7 / 14 / 30
--   risk_level      本周期最高风险等级：none / low / medium / high（来自 t_risk_alert）
--   metrics_json    结构化指标 JSON（全部由数据库统计得出，未调用大模型）
--   record_count    本周期有效康复记录数（运动记录 + 不适记录，已排除软删除）
--   generated_type  生成方式：rule（规则统计）/ legacy（旧版总结）
--   updated_at      最近一次重新生成/更新时间
--   status          状态：active（有效）/ expired（同周期有效记录不足 3 条时标记过期，不再展示）
--   expired_at      标记过期时间；同周期重新生成有效总结时清空
-- 兼容说明：
--   - 旧总结行保留原内容与 created_at，不追溯修改正文与 data_basis；
--   - 旧行 period_days 按日期差回填，generated_type 标记为 legacy；
--   - 添加唯一键前先清理同患者同周期的历史重复行（保留 id 最大的一条）。
-- 执行方式：mysql --default-character-set=utf8mb4 -u root -p < 本文件
-- ============================================================

USE fitness;

-- ---------- 1. 补充字段（可重复执行） ----------
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_stage_summary' AND COLUMN_NAME = 'period_days');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_stage_summary ADD COLUMN period_days INT DEFAULT NULL COMMENT ''统计周期天数（7/14/30）'' AFTER period_end',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_stage_summary' AND COLUMN_NAME = 'risk_level');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_stage_summary ADD COLUMN risk_level VARCHAR(20) DEFAULT NULL COMMENT ''本周期最高风险等级：none/low/medium/high'' AFTER data_basis',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_stage_summary' AND COLUMN_NAME = 'metrics_json');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_stage_summary ADD COLUMN metrics_json MEDIUMTEXT DEFAULT NULL COMMENT ''结构化指标 JSON（数据库统计，未使用大模型）'' AFTER risk_level',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_stage_summary' AND COLUMN_NAME = 'record_count');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_stage_summary ADD COLUMN record_count INT DEFAULT NULL COMMENT ''本周期有效康复记录数（运动+不适，排除软删除）'' AFTER metrics_json',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_stage_summary' AND COLUMN_NAME = 'generated_type');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_stage_summary ADD COLUMN generated_type VARCHAR(20) DEFAULT NULL COMMENT ''生成方式：rule（规则统计）/legacy（旧版总结）'' AFTER record_count',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_stage_summary' AND COLUMN_NAME = 'updated_at');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_stage_summary ADD COLUMN updated_at DATETIME DEFAULT NULL COMMENT ''最近一次重新生成/更新时间'' AFTER created_at',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_stage_summary' AND COLUMN_NAME = 'status');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_stage_summary ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT ''active'' COMMENT ''状态：active有效 / expired已过期（同周期有效记录不足3条时标记）'' AFTER updated_at',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_stage_summary' AND COLUMN_NAME = 'expired_at');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_stage_summary ADD COLUMN expired_at DATETIME DEFAULT NULL COMMENT ''标记过期时间（同周期重新生成有效总结时清空）'' AFTER status',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 2. 旧数据兼容回填（只填空值，可重复执行） ----------
UPDATE t_stage_summary
SET period_days = DATEDIFF(period_end, period_start) + 1
WHERE period_days IS NULL AND period_start IS NOT NULL AND period_end IS NOT NULL;

UPDATE t_stage_summary
SET generated_type = 'legacy'
WHERE generated_type IS NULL;

UPDATE t_stage_summary
SET updated_at = created_at
WHERE updated_at IS NULL;

UPDATE t_stage_summary
SET status = 'active'
WHERE status IS NULL OR status = '';

-- ---------- 3. 清理同患者同周期历史重复行（保留 id 最大），再加唯一键 ----------
DELETE s1 FROM t_stage_summary s1
JOIN t_stage_summary s2
  ON s1.patient_id = s2.patient_id
 AND s1.period_start = s2.period_start
 AND s1.period_end = s2.period_end
 AND s1.id < s2.id
WHERE s1.period_start IS NOT NULL AND s1.period_end IS NOT NULL;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_stage_summary' AND INDEX_NAME = 'uk_sum_patient_period');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_stage_summary ADD UNIQUE KEY uk_sum_patient_period (patient_id, period_start, period_end)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_stage_summary' AND INDEX_NAME = 'idx_sum_patient_period_days');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_stage_summary ADD INDEX idx_sum_patient_period_days (patient_id, period_days, period_end)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 4. 校验查询（只读，可单独执行） ----------
-- SHOW CREATE TABLE t_stage_summary;
-- SELECT id, patient_id, period_start, period_end, period_days, risk_level, record_count, generated_type, status, expired_at, created_at, updated_at
--   FROM t_stage_summary ORDER BY id;
-- SELECT patient_id, period_start, period_end, COUNT(*) AS cnt
--   FROM t_stage_summary GROUP BY patient_id, period_start, period_end HAVING cnt > 1;
