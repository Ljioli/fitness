-- ============================================================
-- 模块3：康复记录增量迁移（MySQL 8.0）
-- 目标：
--   1. 扩展 t_exercise_record：运动项目编码、组数、次数、主观疲劳度、
--      训练前后疼痛评分、完成情况、停止原因、更新时间、软删除；
--   2. 扩展 t_discomfort_record：关联运动、身体部位编码、症状类型、
--      疼痛评分、持续时间、触发场景、更新时间、软删除；
--   3. 补充统一字典（英文编码入库，中文名称展示）；
--   4. 回填旧数据编码，保留全部旧字段与旧数据，不删除表/字段；
--   5. 可重复执行，不要求清空数据库或重新执行 init.sql。
--
-- 旧数据映射说明：
--   - 运动强度：低/低强度 -> low；中/中强度/中等/中等强度 -> medium；
--               高/高强度 -> high（已是 low/medium/high 的保持不变）；
--   - 严重程度：轻/轻度 -> mild；中/中度 -> moderate；重/重度 -> severe；
--   - 运动项目：按 t_dict(exercise_item) 中文名称匹配回填 exercise_code；
--               未匹配的旧项目统一记为 other，exercise_type 原文保留用于展示；
--   - 身体部位：按 t_dict(injury_part) 精确匹配；未精确匹配时按关键字推断：
--               含“膝/髌” -> knee，含“踝” -> ankle，含“肩” -> shoulder，
--               含“腰/背” -> lumbar，含“颈” -> cervical，含“肘” -> elbow，
--               含“髋” -> hip，其余 -> other；body_part 原文保留用于展示；
--   - 旧记录未填写的 completion_status / symptom_type / pain_score /
--     duration_minutes / trigger_scene 等保持 NULL，不编造历史数据，
--     前端按“未填写/旧记录”展示。
--
-- 执行方式：mysql --default-character-set=utf8mb4 -u root -p < 本文件
-- ============================================================

USE fitness;

-- ---------- 1. 扩展 t_exercise_record 字段（逐列判断是否存在） ----------
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_exercise_record' AND COLUMN_NAME = 'exercise_code');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_exercise_record ADD COLUMN exercise_code VARCHAR(50) DEFAULT NULL COMMENT ''运动项目字典编码(exercise_item)'' AFTER exercise_type',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_exercise_record' AND COLUMN_NAME = 'sets');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_exercise_record ADD COLUMN sets INT DEFAULT NULL COMMENT ''组数'' AFTER duration',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_exercise_record' AND COLUMN_NAME = 'reps');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_exercise_record ADD COLUMN reps INT DEFAULT NULL COMMENT ''每组次数'' AFTER sets',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_exercise_record' AND COLUMN_NAME = 'rpe');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_exercise_record ADD COLUMN rpe INT DEFAULT NULL COMMENT ''主观疲劳度(1-10)'' AFTER intensity',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_exercise_record' AND COLUMN_NAME = 'pain_before');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_exercise_record ADD COLUMN pain_before INT DEFAULT NULL COMMENT ''训练前疼痛评分(0-10)'' AFTER rpe',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_exercise_record' AND COLUMN_NAME = 'pain_after');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_exercise_record ADD COLUMN pain_after INT DEFAULT NULL COMMENT ''训练后疼痛评分(0-10)'' AFTER pain_before',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_exercise_record' AND COLUMN_NAME = 'completion_status');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_exercise_record ADD COLUMN completion_status VARCHAR(20) DEFAULT NULL COMMENT ''完成情况编码(completion_status)'' AFTER pain_after',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_exercise_record' AND COLUMN_NAME = 'stop_reason');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_exercise_record ADD COLUMN stop_reason VARCHAR(500) DEFAULT NULL COMMENT ''未完成或中途停止原因'' AFTER completion_status',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_exercise_record' AND COLUMN_NAME = 'updated_at');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_exercise_record ADD COLUMN updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT ''更新时间'' AFTER created_at',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_exercise_record' AND COLUMN_NAME = 'deleted');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_exercise_record ADD COLUMN deleted TINYINT NOT NULL DEFAULT 0 COMMENT ''软删除标记：0未删除 1已删除'' AFTER updated_at',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_exercise_record' AND INDEX_NAME = 'idx_ex_patient_date_del');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_exercise_record ADD INDEX idx_ex_patient_date_del (patient_id, exercise_date, deleted)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 2. 扩展 t_discomfort_record 字段（逐列判断是否存在） ----------
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_discomfort_record' AND COLUMN_NAME = 'exercise_record_id');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_discomfort_record ADD COLUMN exercise_record_id BIGINT DEFAULT NULL COMMENT ''关联运动记录ID，空表示独立不适记录'' AFTER patient_id',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_discomfort_record' AND COLUMN_NAME = 'body_part_code');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_discomfort_record ADD COLUMN body_part_code VARCHAR(50) DEFAULT NULL COMMENT ''不适部位字典编码(复用 injury_part)'' AFTER body_part',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_discomfort_record' AND COLUMN_NAME = 'symptom_type');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_discomfort_record ADD COLUMN symptom_type VARCHAR(30) DEFAULT NULL COMMENT ''症状类型编码(symptom_type)'' AFTER body_part_code',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_discomfort_record' AND COLUMN_NAME = 'pain_score');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_discomfort_record ADD COLUMN pain_score INT DEFAULT NULL COMMENT ''疼痛评分(0-10)'' AFTER symptom_type',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_discomfort_record' AND COLUMN_NAME = 'duration_minutes');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_discomfort_record ADD COLUMN duration_minutes INT DEFAULT NULL COMMENT ''持续时间(分钟)'' AFTER pain_score',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_discomfort_record' AND COLUMN_NAME = 'trigger_scene');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_discomfort_record ADD COLUMN trigger_scene VARCHAR(30) DEFAULT NULL COMMENT ''触发场景编码(trigger_scene)'' AFTER duration_minutes',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_discomfort_record' AND COLUMN_NAME = 'updated_at');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_discomfort_record ADD COLUMN updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT ''更新时间'' AFTER created_at',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_discomfort_record' AND COLUMN_NAME = 'deleted');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_discomfort_record ADD COLUMN deleted TINYINT NOT NULL DEFAULT 0 COMMENT ''软删除标记：0未删除 1已删除'' AFTER updated_at',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_discomfort_record' AND INDEX_NAME = 'idx_dis_exercise');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_discomfort_record ADD INDEX idx_dis_exercise (exercise_record_id)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_discomfort_record' AND INDEX_NAME = 'idx_dis_patient_time_del');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_discomfort_record ADD INDEX idx_dis_patient_time_del (patient_id, occur_time, deleted)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 3. 补充统一字典（可重复执行，英文编码 + 中文名称） ----------
INSERT INTO t_dict (dict_type, dict_code, dict_name, sort, enabled) VALUES
('intensity', 'low',       '低强度', 1, 1),
('intensity', 'medium',    '中等强度', 2, 1),
('intensity', 'high',      '高强度', 3, 1),
('completion_status', 'completed', '已完成', 1, 1),
('completion_status', 'partial',   '部分完成', 2, 1),
('completion_status', 'stopped',   '中途停止', 3, 1),
('severity', 'mild',     '轻度', 1, 1),
('severity', 'moderate', '中度', 2, 1),
('severity', 'severe',   '重度', 3, 1),
('exercise_item', 'knee_flexion_extension', '膝关节屈伸练习', 1, 1),
('exercise_item', 'quadriceps_training',    '股四头肌训练',   2, 1),
('exercise_item', 'hamstring_stretch',      '腘绳肌拉伸',     3, 1),
('exercise_item', 'wall_squat',             '靠墙静蹲',       4, 1),
('exercise_item', 'balance_training',       '平衡训练',       5, 1),
('exercise_item', 'brisk_walking',          '快走',           6, 1),
('exercise_item', 'jogging',                '慢跑',           7, 1),
('exercise_item', 'swimming',               '游泳',           8, 1),
('exercise_item', 'cycling',                '骑行',           9, 1),
('exercise_item', 'other',                  '其他运动',       10, 1),
('symptom_type', 'pain',        '疼痛',     1, 1),
('symptom_type', 'swelling',    '肿胀',     2, 1),
('symptom_type', 'stiffness',   '僵硬',     3, 1),
('symptom_type', 'weakness',    '无力',     4, 1),
('symptom_type', 'numbness',    '麻木',     5, 1),
('symptom_type', 'instability', '关节不稳', 6, 1),
('symptom_type', 'clicking',    '弹响',     7, 1),
('symptom_type', 'other',       '其他症状', 8, 1),
('trigger_scene', 'during_exercise', '运动中',     1, 1),
('trigger_scene', 'after_exercise',  '运动后',     2, 1),
('trigger_scene', 'daily_activity',  '日常活动',   3, 1),
('trigger_scene', 'sleep',           '睡眠中',     4, 1),
('trigger_scene', 'other',           '其他场景',   5, 1),
('injury_part', 'knee',      '膝关节',   1, 1),
('injury_part', 'ankle',     '踝关节',   2, 1),
('injury_part', 'shoulder',  '肩关节',   3, 1),
('injury_part', 'lumbar',    '腰部',     4, 1),
('injury_part', 'cervical',  '颈部',     5, 1),
('injury_part', 'elbow',     '肘关节',   6, 1),
('injury_part', 'hip',       '髋关节',   7, 1),
('injury_part', 'other',     '其他部位', 8, 1)
ON DUPLICATE KEY UPDATE
  dict_name = VALUES(dict_name),
  sort = VALUES(sort),
  enabled = VALUES(enabled);

-- ---------- 4. 旧数据编码回填（可重复执行，不覆盖已有编码） ----------

-- 4.1 运动项目：中文名称精确匹配字典编码
UPDATE t_exercise_record er
JOIN t_dict d
  ON d.dict_type = 'exercise_item'
 AND d.enabled = 1
 AND d.dict_name = TRIM(er.exercise_type)
SET er.exercise_code = d.dict_code
WHERE er.exercise_code IS NULL OR TRIM(er.exercise_code) = '';

-- 4.2 运动项目：字典中不存在的旧名称归入 other，exercise_type 原文保留用于展示
UPDATE t_exercise_record
SET exercise_code = 'other'
WHERE (exercise_code IS NULL OR TRIM(exercise_code) = '')
  AND exercise_type IS NOT NULL AND TRIM(exercise_type) <> '';

-- 4.3 运动强度：旧中文写法映射为 low / medium / high
UPDATE t_exercise_record
SET intensity = CASE TRIM(intensity)
  WHEN '低' THEN 'low'
  WHEN '低强度' THEN 'low'
  WHEN '中' THEN 'medium'
  WHEN '中强度' THEN 'medium'
  WHEN '中等' THEN 'medium'
  WHEN '中等强度' THEN 'medium'
  WHEN '高' THEN 'high'
  WHEN '高强度' THEN 'high'
  ELSE TRIM(intensity)
END
WHERE TRIM(intensity) IN ('低', '低强度', '中', '中强度', '中等', '中等强度', '高', '高强度');

-- 4.4 不适部位：先按字典名称精确匹配（复用 injury_part 统一身体部位编码）
UPDATE t_discomfort_record dr
JOIN t_dict d
  ON d.dict_type = 'injury_part'
 AND d.enabled = 1
 AND d.dict_name = TRIM(dr.body_part)
SET dr.body_part_code = d.dict_code
WHERE dr.body_part_code IS NULL OR TRIM(dr.body_part_code) = '';

-- 4.5 不适部位：旧自由文本按关键字推断编码，body_part 原文保留用于展示
UPDATE t_discomfort_record
SET body_part_code = CASE
  WHEN body_part LIKE '%膝%' OR body_part LIKE '%髌%' THEN 'knee'
  WHEN body_part LIKE '%踝%' THEN 'ankle'
  WHEN body_part LIKE '%肩%' THEN 'shoulder'
  WHEN body_part LIKE '%腰%' OR body_part LIKE '%背%' THEN 'lumbar'
  WHEN body_part LIKE '%颈%' THEN 'cervical'
  WHEN body_part LIKE '%肘%' THEN 'elbow'
  WHEN body_part LIKE '%髋%' THEN 'hip'
  ELSE 'other'
END
WHERE (body_part_code IS NULL OR TRIM(body_part_code) = '')
  AND body_part IS NOT NULL AND TRIM(body_part) <> '';

-- 4.6 严重程度：旧中文写法映射为 mild / moderate / severe
UPDATE t_discomfort_record
SET severity = CASE TRIM(severity)
  WHEN '轻' THEN 'mild'
  WHEN '轻度' THEN 'mild'
  WHEN '中' THEN 'moderate'
  WHEN '中度' THEN 'moderate'
  WHEN '重' THEN 'severe'
  WHEN '重度' THEN 'severe'
  ELSE TRIM(severity)
END
WHERE TRIM(severity) IN ('轻', '轻度', '中', '中度', '重', '重度');

-- ---------- 5. 校验查询（只读，可单独执行） ----------
-- SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT
--   FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = 'fitness' AND TABLE_NAME = 't_exercise_record'
--    AND COLUMN_NAME IN ('exercise_code','sets','reps','rpe','pain_before','pain_after',
--                        'completion_status','stop_reason','updated_at','deleted');
-- SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT
--   FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = 'fitness' AND TABLE_NAME = 't_discomfort_record'
--    AND COLUMN_NAME IN ('exercise_record_id','body_part_code','symptom_type','pain_score',
--                        'duration_minutes','trigger_scene','updated_at','deleted');
-- SELECT dict_type, dict_code, dict_name, sort, enabled FROM t_dict
--  WHERE dict_type IN ('intensity','completion_status','severity','exercise_item',
--                      'symptom_type','trigger_scene','injury_part')
--  ORDER BY dict_type, sort, id;
-- SELECT id, exercise_type, exercise_code, intensity, completion_status, deleted FROM t_exercise_record ORDER BY id;
-- SELECT id, body_part, body_part_code, severity, exercise_record_id, deleted FROM t_discomfort_record ORDER BY id;
