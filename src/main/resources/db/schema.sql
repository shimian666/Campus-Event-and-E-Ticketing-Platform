-- =============================================================================
-- 校园大型活动报名与电子票务平台 · 建表脚本
-- 约定：本文件由 spring.sql.init 在每次启动时执行，因此**只允许** CREATE TABLE IF NOT EXISTS。
--       后期若需要改表结构，必须改用 ALTER + Flyway 或手工执行，不允许往这里追加 ALTER（文档 18.3）。
--       各模块在本文件末尾追加自己负责的表，保持幂等。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- M9 站内通知（文档第 12 章）
-- 设计要点：
--   1) user_id 可空，NULL 表示广播（发给所有人），查询用 (user_id = ? OR user_id IS NULL)；
--   2) 本表**没有 deleted 列**（文档 12.5 明确），不做逻辑删除；
--   3) 不建外键：event_id / user_id 只做关联查询，加外键会让每次写通知都给父行加共享锁（文档 17.3）；
--   4) read_flag 是单值，广播通知的「已读」因此是全局语义，这是文档标注的已知限制。
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `notice` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`    BIGINT       NULL     COMMENT '接收人；NULL 表示广播',
  `event_id`   BIGINT       NULL     COMMENT '关联活动，可空',
  `type`       VARCHAR(32)  NOT NULL COMMENT 'REGISTER_SUCCESS / EVENT_CHANGED / EVENT_REMINDER / REFUND',
  `title`      VARCHAR(100) NOT NULL COMMENT '标题',
  `content`    VARCHAR(500) NOT NULL COMMENT '正文',
  `read_flag`  TINYINT      NOT NULL DEFAULT 0 COMMENT '0 未读 / 1 已读',
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_notice_user_read` (`user_id`, `read_flag`, `created_at`),
  KEY `idx_notice_type` (`type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内通知';
