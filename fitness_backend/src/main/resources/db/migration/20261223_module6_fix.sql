-- ============================================================
-- 模块6修复：t_chat_session.request_id 唯一键（MySQL 8.0）
-- 目标：
--   1. 受理并发时数据库层保证一个求助申请最多只有一条聊天会话；
--   2. 迁移前处理历史重复会话数据：同一 request_id 保留 id 最小的一条作为主会话，
--      把重复会话下的聊天消息全部迁移到主会话（不丢失历史消息），
--      若任一重复会话为 read_only 则主会话标记为 read_only 并补齐关闭时间，最后删除重复会话；
--   3. 建立唯一键 uk_session_request (request_id)，可重复执行；
--   4. 不删除既有表与业务数据，不要求清空数据库或重新执行 init.sql。
-- 执行方式：先备份数据库，再执行 mysql --default-character-set=utf8mb4 -u root -p < 本文件
-- ============================================================

USE fitness;

-- ---------- 1. 合并同一申请的重复会话（保留最小 id 的主会话，消息不丢失） ----------
DROP TEMPORARY TABLE IF EXISTS tmp_chat_session_dup;
CREATE TEMPORARY TABLE tmp_chat_session_dup AS
SELECT request_id,
       MIN(id) AS keep_id,
       MAX(CASE WHEN status = 'read_only' THEN 1 ELSE 0 END) AS any_read_only,
       MIN(closed_at) AS earliest_closed_at
FROM t_chat_session
GROUP BY request_id
HAVING COUNT(*) > 1;

UPDATE t_chat_message m
JOIN t_chat_session s ON s.id = m.session_id
JOIN tmp_chat_session_dup d ON d.request_id = s.request_id
SET m.session_id = d.keep_id
WHERE s.id <> d.keep_id;

UPDATE t_chat_session s
JOIN tmp_chat_session_dup d ON d.keep_id = s.id
SET s.status = IF(d.any_read_only = 1, 'read_only', s.status),
    s.closed_at = COALESCE(s.closed_at, d.earliest_closed_at);

DELETE s FROM t_chat_session s
JOIN tmp_chat_session_dup d ON d.request_id = s.request_id
WHERE s.id <> d.keep_id;

DROP TEMPORARY TABLE IF EXISTS tmp_chat_session_dup;

-- ---------- 2. 建立 request_id 唯一键 ----------
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_chat_session' AND INDEX_NAME = 'uk_session_request');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE t_chat_session ADD UNIQUE KEY uk_session_request (request_id)',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 3. 校验查询（只读，可单独执行） ----------
-- SELECT request_id, COUNT(*) AS cnt FROM t_chat_session GROUP BY request_id HAVING COUNT(*) > 1;
-- SELECT INDEX_NAME, NON_UNIQUE, GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS cols
--   FROM information_schema.STATISTICS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_chat_session'
--  GROUP BY INDEX_NAME, NON_UNIQUE;
