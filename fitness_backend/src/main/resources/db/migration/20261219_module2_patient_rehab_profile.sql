-- ============================================================
-- 模块2：患者康复档案增量迁移（MySQL 8.0）
-- 目标：在 t_patient 中扩展“一名患者一个当前康复档案”字段
-- 特性：
--   1. 可重复执行：字段已存在时跳过，不删除任何表/字段；
--   2. 不清空数据库，不要求重新执行 init.sql；
--   3. 字典值使用英文编码入库，前端通过 dict_name 显示中文；
--   4. 旧数据映射：
--      - t_patient 原有 gender/birth_date/height/weight/medical_history 原样保留；
--      - 新增康复档案字段默认 NULL，profile_completed 默认 0（待完善）；
--      - 若旧行已存在核心三项（injury_part/injury_type/rehab_stage），
--        按与后端一致的规则回填 profile_completed=1，否则为 0；
--      - 不把 medical_history 强行拆分为结构化字段，既往病史继续保留在基本信息中。
-- 执行方式：mysql --default-character-set=utf8mb4 -u root -p < 本文件
-- ============================================================

USE fitness;

-- ---------- 1. 扩展 t_patient 字段（逐列判断是否存在） ----------
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_patient' AND COLUMN_NAME = 'injury_part');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_patient ADD COLUMN injury_part VARCHAR(50) DEFAULT NULL COMMENT ''受伤部位字典编码'' AFTER medical_history',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_patient' AND COLUMN_NAME = 'injury_type');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_patient ADD COLUMN injury_type VARCHAR(100) DEFAULT NULL COMMENT ''损伤/诊断名称'' AFTER injury_part',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_patient' AND COLUMN_NAME = 'injury_date');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_patient ADD COLUMN injury_date DATE DEFAULT NULL COMMENT ''受伤日期'' AFTER injury_type',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_patient' AND COLUMN_NAME = 'surgery_date');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_patient ADD COLUMN surgery_date DATE DEFAULT NULL COMMENT ''手术日期'' AFTER injury_date',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_patient' AND COLUMN_NAME = 'rehab_stage');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_patient ADD COLUMN rehab_stage VARCHAR(30) DEFAULT NULL COMMENT ''康复阶段字典编码'' AFTER surgery_date',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_patient' AND COLUMN_NAME = 'rehab_goal');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_patient ADD COLUMN rehab_goal VARCHAR(500) DEFAULT NULL COMMENT ''康复目标'' AFTER rehab_stage',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_patient' AND COLUMN_NAME = 'contraindications');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_patient ADD COLUMN contraindications VARCHAR(500) DEFAULT NULL COMMENT ''禁忌事项'' AFTER rehab_goal',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_patient' AND COLUMN_NAME = 'current_symptoms');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_patient ADD COLUMN current_symptoms VARCHAR(500) DEFAULT NULL COMMENT ''当前主要症状'' AFTER contraindications',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_patient' AND COLUMN_NAME = 'allergy_history');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_patient ADD COLUMN allergy_history VARCHAR(255) DEFAULT NULL COMMENT ''过敏史'' AFTER current_symptoms',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_patient' AND COLUMN_NAME = 'profile_completed');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_patient ADD COLUMN profile_completed TINYINT NOT NULL DEFAULT 0 COMMENT ''档案是否完善：0否 1是'' AFTER allergy_history',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 2. 按统一规则回填 profile_completed（旧数据默认 0） ----------
UPDATE t_patient
SET profile_completed = CASE
  WHEN injury_part IS NOT NULL AND TRIM(injury_part) <> ''
   AND injury_type IS NOT NULL AND TRIM(injury_type) <> ''
   AND rehab_stage IS NOT NULL AND TRIM(rehab_stage) <> ''
  THEN 1 ELSE 0 END;

-- ---------- 3. 补充字典项（可重复执行） ----------
INSERT INTO t_dict (dict_type, dict_code, dict_name, sort, enabled) VALUES
('injury_part', 'knee',      '膝关节',   1, 1),
('injury_part', 'ankle',     '踝关节',   2, 1),
('injury_part', 'shoulder',  '肩关节',   3, 1),
('injury_part', 'lumbar',    '腰部',     4, 1),
('injury_part', 'cervical',  '颈部',     5, 1),
('injury_part', 'elbow',     '肘关节',   6, 1),
('injury_part', 'hip',       '髋关节',   7, 1),
('injury_part', 'other',     '其他部位', 8, 1),
('rehab_stage', 'acute',         '急性期',     1, 1),
('rehab_stage', 'recovery',      '恢复期',     2, 1),
('rehab_stage', 'strengthening', '强化期',     3, 1),
('rehab_stage', 'return_sport',  '重返运动期', 4, 1)
ON DUPLICATE KEY UPDATE
  dict_name = VALUES(dict_name),
  sort = VALUES(sort),
  enabled = VALUES(enabled);

-- ---------- 4. 校验查询（只读，可单独执行） ----------
-- SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT
--   FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = 'fitness' AND TABLE_NAME = 't_patient'
--    AND COLUMN_NAME IN ('injury_part','injury_type','injury_date','surgery_date','rehab_stage',
--                        'rehab_goal','contraindications','current_symptoms','allergy_history','profile_completed');
-- SELECT dict_type, dict_code, dict_name, sort, enabled FROM t_dict
--  WHERE dict_type IN ('injury_part','rehab_stage') ORDER BY dict_type, sort;
