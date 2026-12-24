-- ============================================================
-- 模块7：康复知识库内容与元数据（MySQL 8.0）
-- 目标：
--   1. t_knowledge_doc 增加正文、适用部位、损伤类型、康复阶段、标签、
--      来源、禁忌与注意事项、处理失败原因等字段；
--   2. 统一处理状态枚举为 pending / processing / success / failed，
--      原 completed/complete/done 兼容迁移为 success，并增加 CHECK 约束；
--   3. 患者端仅展示 enabled=1 且 process_status='success' 且正文非空的知识；
--      管理员停用文档后患者端立即不可见；
--   4. 补充知识分类字典，支撑按部位、阶段、分类筛选与档案相关推荐；
--   5. 为现有示例文档补齐正文与元数据，并补充少量通用康复教育示例文档；
--      不接入 Embedding、向量库或大模型，不批量生成未经审核的医学内容；
--   6. 可重复执行，不删除表/字段/既有业务数据，不要求重新执行 init.sql。
--
-- 执行方式：mysql --default-character-set=utf8mb4 -u root -p < 本文件
-- ============================================================

USE fitness;

-- ---------- 1. 扩展 t_knowledge_doc 字段（逐列判断是否存在） ----------
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND COLUMN_NAME = 'body_part');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD COLUMN body_part VARCHAR(50) DEFAULT NULL COMMENT ''适用部位字典编码(injury_part)'' AFTER category',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND COLUMN_NAME = 'injury_type');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD COLUMN injury_type VARCHAR(100) DEFAULT NULL COMMENT ''损伤类型'' AFTER body_part',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND COLUMN_NAME = 'rehab_stage');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD COLUMN rehab_stage VARCHAR(30) DEFAULT NULL COMMENT ''康复阶段字典编码(rehab_stage)'' AFTER injury_type',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND COLUMN_NAME = 'tags');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD COLUMN tags VARCHAR(500) DEFAULT NULL COMMENT ''标签，英文逗号分隔'' AFTER rehab_stage',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND COLUMN_NAME = 'content');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD COLUMN content MEDIUMTEXT DEFAULT NULL COMMENT ''知识正文'' AFTER description',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND COLUMN_NAME = 'source');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD COLUMN source VARCHAR(200) DEFAULT NULL COMMENT ''来源'' AFTER content',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND COLUMN_NAME = 'contraindications');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD COLUMN contraindications VARCHAR(1000) DEFAULT NULL COMMENT ''禁忌与注意事项'' AFTER source',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND COLUMN_NAME = 'failure_reason');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD COLUMN failure_reason VARCHAR(500) DEFAULT NULL COMMENT ''处理失败原因（仅管理员可见）'' AFTER process_status',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 2. 统一处理状态枚举 ----------
UPDATE t_knowledge_doc
SET process_status = 'success'
WHERE LOWER(TRIM(process_status)) IN ('completed', 'complete', 'done');

UPDATE t_knowledge_doc SET process_status = 'processing'
WHERE LOWER(TRIM(process_status)) = 'processing';

UPDATE t_knowledge_doc SET process_status = 'success'
WHERE LOWER(TRIM(process_status)) = 'success';

UPDATE t_knowledge_doc SET process_status = 'failed'
WHERE LOWER(TRIM(process_status)) = 'failed';

UPDATE t_knowledge_doc SET process_status = 'pending'
WHERE process_status IS NULL OR TRIM(process_status) = '' OR LOWER(TRIM(process_status)) = 'pending';

UPDATE t_knowledge_doc
SET failure_reason = COALESCE(failure_reason, CONCAT('历史处理状态未识别：', process_status)),
    process_status = 'failed'
WHERE process_status NOT IN ('pending', 'processing', 'success', 'failed');

-- 统一字段默认值、注释与 CHECK 约束（CHECK 约束在 MySQL 8.0.16+ 生效）
ALTER TABLE t_knowledge_doc
  MODIFY COLUMN process_status VARCHAR(20) NOT NULL DEFAULT 'pending'
  COMMENT '处理状态：pending/processing/success/failed';

ALTER TABLE t_knowledge_doc
  MODIFY COLUMN enabled TINYINT(1) NOT NULL DEFAULT 0
  COMMENT '是否启用：0停用 1启用（仅处理完成且正文非空可启用）';

SET @chk_exists := (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc'
    AND CONSTRAINT_NAME = 'chk_kd_process_status' AND CONSTRAINT_TYPE = 'CHECK');
SET @ddl := IF(@chk_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD CONSTRAINT chk_kd_process_status CHECK (process_status IN (''pending'', ''processing'', ''success'', ''failed''))',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 3. 查询与筛选索引 ----------
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND INDEX_NAME = 'idx_kd_visible');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD INDEX idx_kd_visible (enabled, process_status)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND INDEX_NAME = 'idx_kd_category');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD INDEX idx_kd_category (category)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND INDEX_NAME = 'idx_kd_body_part');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD INDEX idx_kd_body_part (body_part)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_knowledge_doc' AND INDEX_NAME = 'idx_kd_stage');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_knowledge_doc ADD INDEX idx_kd_stage (rehab_stage)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 4. 补充知识分类字典（可重复执行） ----------
INSERT INTO t_dict (dict_type, dict_code, dict_name, sort, enabled)
SELECT 'knowledge_category', 'shoulder', '肩关节康复', 4, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM t_dict WHERE dict_type = 'knowledge_category' AND dict_code = 'shoulder');

INSERT INTO t_dict (dict_type, dict_code, dict_name, sort, enabled)
SELECT 'knowledge_category', 'lumbar', '腰部康复', 5, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM t_dict WHERE dict_type = 'knowledge_category' AND dict_code = 'lumbar');

INSERT INTO t_dict (dict_type, dict_code, dict_name, sort, enabled)
SELECT 'knowledge_category', 'cervical', '颈部康复', 6, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM t_dict WHERE dict_type = 'knowledge_category' AND dict_code = 'cervical');

INSERT INTO t_dict (dict_type, dict_code, dict_name, sort, enabled)
SELECT 'knowledge_category', 'elbow', '肘关节康复', 7, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM t_dict WHERE dict_type = 'knowledge_category' AND dict_code = 'elbow');

INSERT INTO t_dict (dict_type, dict_code, dict_name, sort, enabled)
SELECT 'knowledge_category', 'hip', '髋关节康复', 8, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM t_dict WHERE dict_type = 'knowledge_category' AND dict_code = 'hip');

-- ---------- 5. 示例知识文档（仅通用康复教育内容，不作为诊疗依据） ----------
-- 为历史示例文档补齐正文与元数据（仅在正文为空时执行，不覆盖管理员后续编辑）
UPDATE t_knowledge_doc
SET content = '一、阶段目标\n术后早期以控制肿胀与疼痛、保护修复组织、逐步恢复关节活动度和激活股四头肌为主。具体负重时间、支具使用和活动度上限需遵医嘱或由康复师评估后确定。\n\n二、训练原则\n1. 循序渐进：从无痛或轻微不适范围内的动作开始，不与其他患者比较进度。\n2. 以症状为信号：训练后疼痛或肿胀明显加重、持续到第二天未缓解时，应减少负荷并联系康复师。\n3. 规律评估：按康复师安排复查，不自行大幅增加活动度、负重或训练次数。\n\n三、常见早期练习（需在专业人员指导下进行）\n1. 踝泵：通过踝关节屈伸促进下肢循环，具体次数与频率遵医嘱。\n2. 股四头肌等长收缩：在不引起明显疼痛的前提下激活大腿前侧肌肉。\n3. 关节活动度练习：在允许范围内缓慢进行，不强行追求角度。\n\n四、需要暂停训练并及时咨询的情况\n出现突发剧烈疼痛、关节明显肿胀或发热、关节交锁或明显不稳、伤口渗液红肿等情况时，应停止自行训练，及时联系康复师或就医。',
    body_part = COALESCE(body_part, 'knee'),
    injury_type = COALESCE(injury_type, '前交叉韧带重建'),
    rehab_stage = COALESCE(rehab_stage, 'acute'),
    tags = COALESCE(NULLIF(TRIM(tags), ''), '膝关节,前交叉韧带,术后早期,消肿,关节活动度'),
    source = COALESCE(NULLIF(TRIM(source), ''), '示例康复教育资料（通用原则，具体方案请遵医嘱）'),
    contraindications = COALESCE(NULLIF(TRIM(contraindications), ''), '早期避免自行深蹲超过医嘱范围、避免跑跳、急停急转和负重扭转；不擅自拆除支具或增加负重；训练后症状明显加重时暂停训练并咨询康复师。'),
    process_status = 'success',
    failure_reason = NULL
WHERE title = '膝关节前交叉韧带重建术后早期康复要点'
  AND (content IS NULL OR TRIM(content) = '');

INSERT INTO t_knowledge_doc
  (title, category, body_part, injury_type, rehab_stage, tags, description, content, source, contraindications, file_url, process_status, failure_reason, enabled)
SELECT
  '膝关节前交叉韧带重建术后早期康复要点',
  '膝关节康复',
  'knee',
  '前交叉韧带重建',
  'acute',
  '膝关节,前交叉韧带,术后早期,消肿,关节活动度',
  '介绍术后早期消肿、关节活动度训练与股四头肌激活的注意事项',
  '一、阶段目标\n术后早期以控制肿胀与疼痛、保护修复组织、逐步恢复关节活动度和激活股四头肌为主。具体负重时间、支具使用和活动度上限需遵医嘱或由康复师评估后确定。\n\n二、训练原则\n1. 循序渐进：从无痛或轻微不适范围内的动作开始，不与其他患者比较进度。\n2. 以症状为信号：训练后疼痛或肿胀明显加重、持续到第二天未缓解时，应减少负荷并联系康复师。\n3. 规律评估：按康复师安排复查，不自行大幅增加活动度、负重或训练次数。\n\n三、常见早期练习（需在专业人员指导下进行）\n1. 踝泵：通过踝关节屈伸促进下肢循环，具体次数与频率遵医嘱。\n2. 股四头肌等长收缩：在不引起明显疼痛的前提下激活大腿前侧肌肉。\n3. 关节活动度练习：在允许范围内缓慢进行，不强行追求角度。\n\n四、需要暂停训练并及时咨询的情况\n出现突发剧烈疼痛、关节明显肿胀或发热、关节交锁或明显不稳、伤口渗液红肿等情况时，应停止自行训练，及时联系康复师或就医。',
  '示例康复教育资料（通用原则，具体方案请遵医嘱）',
  '早期避免自行深蹲超过医嘱范围、避免跑跳、急停急转和负重扭转；不擅自拆除支具或增加负重；训练后症状明显加重时暂停训练并咨询康复师。',
  NULL,
  'success',
  NULL,
  1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM t_knowledge_doc WHERE title = '膝关节前交叉韧带重建术后早期康复要点');

INSERT INTO t_knowledge_doc
  (title, category, body_part, injury_type, rehab_stage, tags, description, content, source, contraindications, file_url, process_status, failure_reason, enabled)
SELECT
  '踝关节扭伤恢复期康复训练原则',
  '踝关节康复',
  'ankle',
  '踝关节扭伤',
  'recovery',
  '踝关节,扭伤,恢复期,平衡训练,活动度',
  '踝关节扭伤恢复期的活动度、力量与平衡训练原则及需要暂停训练的情况',
  '一、恢复期目标\n在急性肿胀和疼痛缓解后，逐步恢复踝关节活动度、周围肌肉力量和本体感觉，为恢复日常行走和运动做准备。恢复进度因人而异，需结合损伤程度和康复师评估。\n\n二、训练原则\n1. 先恢复活动度和基本力量，再逐步增加平衡与功能性训练。\n2. 训练中允许轻微酸胀，但不应出现明显疼痛、肿胀加重或关节不稳。\n3. 护具使用、负重进度和重返运动时间应遵循医生或康复师建议。\n\n三、可关注的内容\n1. 活动度：在无痛范围内缓慢练习，避免暴力牵拉。\n2. 力量：从低负荷等长收缩开始，逐步过渡到负重练习。\n3. 平衡与本体感觉：在安全环境中进行，必要时扶稳支撑物，防止跌倒。\n\n四、需要暂停并就医的情况\n扭伤后无法负重、明显畸形、快速肿胀或淤血明显，或训练中反复出现打软腿、关节不稳时，应停止训练并及时就医或咨询康复师。',
  '示例康复教育资料（通用原则，具体方案请遵医嘱）',
  '急性期明显肿胀、疼痛或无法负重时先就医评估，不自行热敷、揉搓或强行活动；恢复期避免过早进行跑跳、变向和急停急转；训练时如出现明显疼痛或关节不稳应立即停止。',
  NULL,
  'success',
  NULL,
  1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM t_knowledge_doc WHERE title = '踝关节扭伤恢复期康复训练原则');

INSERT INTO t_knowledge_doc
  (title, category, body_part, injury_type, rehab_stage, tags, description, content, source, contraindications, file_url, process_status, failure_reason, enabled)
SELECT
  '康复训练中的疼痛与负荷自我监测',
  '康复常识',
  NULL,
  NULL,
  NULL,
  '疼痛监测,训练负荷,热身,恢复,就医提示',
  '介绍康复训练中观察疼痛、肿胀与负荷反应的方法，以及需要及时就医的信号',
  '一、为什么需要关注疼痛与负荷\n康复训练需要足够的刺激来促进恢复，但负荷增加过快可能导致疼痛、肿胀加重或再次损伤。学会观察训练前后的身体反应，有助于与康复师沟通并调整计划。\n\n二、常用自我观察方法\n1. 训练前记录疼痛程度和关节状态，明显不适时先不训练。\n2. 训练中关注疼痛、肿胀、无力或关节不稳等信号。\n3. 训练后观察症状是否在休息后缓解；若疼痛或肿胀持续加重，应减少负荷并联系康复师。\n\n三、负荷调整原则\n1. 每次只调整一个变量，例如动作难度、次数或负重，便于判断身体反应。\n2. 增加负荷后给身体留出恢复时间，不连续多天叠加高强度训练。\n3. 训练前做好热身，训练后根据康复师建议进行放松。\n\n四、需要及时就医的情况\n突发剧烈疼痛、明显肿胀、关节变形或无法负重、胸痛气促等异常情况，应停止运动并及时就医。本文为通用康复教育内容，不能替代医生或康复师的面诊评估。',
  '示例康复教育资料（通用原则，不替代专业诊疗）',
  '存在未控制的高血压、心脏病等基础疾病时，训练前先咨询医生；训练中如出现胸痛、气促、头晕、剧烈疼痛或关节明显肿胀，应立即停止并就医；不因追求进度而忽视身体警示信号。',
  NULL,
  'success',
  NULL,
  1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM t_knowledge_doc WHERE title = '康复训练中的疼痛与负荷自我监测');

-- ---------- 6. 校验查询（只读，可单独执行） ----------
-- SELECT process_status, enabled, COUNT(*) AS cnt FROM t_knowledge_doc GROUP BY process_status, enabled;
-- SELECT id, title, category, body_part, injury_type, rehab_stage, tags, source, enabled, process_status
--   FROM t_knowledge_doc ORDER BY id;
-- SHOW CREATE TABLE t_knowledge_doc;
