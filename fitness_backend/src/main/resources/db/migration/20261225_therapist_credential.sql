-- ============================================================
-- 康复师注册证件上传 + 管理员康复师详情抽屉（MySQL 8.0）
-- 目标：
--   1. t_therapist 增加所在机构、从业年限、审核人、审核时间字段；
--   2. 新增 t_therapist_credential 证件材料表，保存证件文字信息与受控存储的随机文件名；
--   3. 已有康复师不伪造证件数据，无证件时由前端展示“暂无证件材料”；
--   4. 不修改既有账号状态与审核状态规则，不删除表/字段/既有业务数据；
--   5. 可重复执行，不要求重新执行 init.sql。
--
-- 执行方式：mysql --default-character-set=utf8mb4 -u root -p < 本文件
-- ============================================================

USE fitness;

-- ---------- 1. 扩展 t_therapist 字段（逐列判断是否存在） ----------
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_therapist' AND COLUMN_NAME = 'institution');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_therapist ADD COLUMN institution VARCHAR(100) DEFAULT NULL COMMENT ''所在机构'' AFTER title',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_therapist' AND COLUMN_NAME = 'years_of_experience');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_therapist ADD COLUMN years_of_experience INT DEFAULT NULL COMMENT ''从业年限'' AFTER institution',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_therapist' AND COLUMN_NAME = 'auditor_id');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_therapist ADD COLUMN auditor_id BIGINT DEFAULT NULL COMMENT ''审核人用户ID'' AFTER audit_remark',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_therapist' AND COLUMN_NAME = 'audited_at');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE t_therapist ADD COLUMN audited_at DATETIME DEFAULT NULL COMMENT ''审核时间'' AFTER auditor_id',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 2. 新增康复师证件材料表 ----------
CREATE TABLE IF NOT EXISTS t_therapist_credential (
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

-- ---------- 3. 校验查询（只读，可单独执行） ----------
-- SHOW COLUMNS FROM t_therapist;
-- SHOW CREATE TABLE t_therapist_credential;
-- SELECT COUNT(*) AS credential_count FROM t_therapist_credential;
