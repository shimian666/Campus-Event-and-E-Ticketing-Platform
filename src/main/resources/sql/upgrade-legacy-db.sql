-- =====================================================================
-- 存量库补齐脚本（只对「用旧版脚本建过表」的库执行一次）
--
-- 背景：schema.sql 全部是 CREATE TABLE IF NOT EXISTS，对已存在的表什么都不做。
--       所以早期脚本漏掉的列/唯一键/CHECK/外键，重跑 schema.sql **永远补不上**。
--       本文件就是补这些差额，执行完结构应与 schema.sql 完全一致。
--
-- 执行方式（不在 spring.sql.init 里，必须手工执行一次）：
--   mysql -uroot -p --default-character-set=utf8mb4 campus_event < src/main/resources/sql/upgrade-legacy-db.sql
--
-- 幂等性：MySQL 不支持 ADD CONSTRAINT IF NOT EXISTS，重复执行会报
--         「Duplicate key name / Duplicate foreign key constraint name / Check constraint ... already exists」，
--         属预期，可忽略。新库不要执行本文件，直接跑 schema.sql 即可。
--
-- 已知差额（2026-12-14 对 campus_event 实测）：
--   唯一键 15 -> 12（缺 3） 外键 8 -> 1（缺 7）  CHECK 6 -> 2（缺 4）
--   列：ticket_order 缺 session_id、active_session 两列（M7 防重复下单靠它们）
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1) ticket_order：补两列 + 两条唯一键 + 一条外键
--    session_id 用于 uk_order_user_active_session（同一用户同一场次只允许一笔进行中订单）
--    active_session 必须是 STORED 生成列：MySQL 只允许在 STORED 生成列上建唯一索引
--    （当前表为 0 行，加 NOT NULL 列不会失败；若已有数据需先回填 session_id）
-- ---------------------------------------------------------------------
ALTER TABLE ticket_order
    ADD COLUMN session_id BIGINT NOT NULL COMMENT '下单场次，防重复下单用' AFTER event_id,
    ADD COLUMN active_session BIGINT GENERATED ALWAYS AS (
        CASE WHEN status IN ('PENDING', 'PAID') THEN session_id ELSE NULL END
    ) STORED COMMENT '有效订单标记（唯一约束用）' AFTER status,
    ADD UNIQUE KEY uk_order_registration (registration_id),
    ADD UNIQUE KEY uk_order_user_active_session (user_id, active_session),
    ADD CONSTRAINT fk_order_registration FOREIGN KEY (registration_id) REFERENCES registration (id);

-- ---------------------------------------------------------------------
-- 2) order_item：普通索引升级为唯一键（一单一明细）+ 外键 + CHECK
-- ---------------------------------------------------------------------
ALTER TABLE order_item
    DROP INDEX idx_item_order,
    ADD UNIQUE KEY uk_item_order (order_id),
    ADD CONSTRAINT fk_item_order FOREIGN KEY (order_id) REFERENCES ticket_order (id),
    ADD CONSTRAINT ck_item_quantity_one CHECK (quantity = 1);

-- ---------------------------------------------------------------------
-- 3) event_session：报名数不超过名额 + 两条外键
-- ---------------------------------------------------------------------
ALTER TABLE event_session
    ADD CONSTRAINT ck_session_booked CHECK (booked BETWEEN 0 AND capacity),
    ADD CONSTRAINT fk_session_event FOREIGN KEY (event_id) REFERENCES event_info (id),
    ADD CONSTRAINT fk_session_venue FOREIGN KEY (venue_id) REFERENCES venue (id);

-- ---------------------------------------------------------------------
-- 4) event_info：组织者必须是真实用户
-- ---------------------------------------------------------------------
ALTER TABLE event_info
    ADD CONSTRAINT fk_event_organizer FOREIGN KEY (organizer_id) REFERENCES sys_user (id);

-- ---------------------------------------------------------------------
-- 5) ticket_type：两条外键 + 库存上限 CHECK
-- ---------------------------------------------------------------------
ALTER TABLE ticket_type
    ADD CONSTRAINT fk_ticket_event FOREIGN KEY (event_id) REFERENCES event_info (id),
    ADD CONSTRAINT fk_ticket_session FOREIGN KEY (session_id) REFERENCES event_session (id),
    ADD CONSTRAINT ck_ticket_stock_upper CHECK (available_stock <= total_stock);

-- ---------------------------------------------------------------------
-- 6) registration：份数固定为 1（配合 uk_reg_ticket_code 保证一人一码一人入场）
-- ---------------------------------------------------------------------
ALTER TABLE registration
    ADD CONSTRAINT ck_reg_quantity_one CHECK (quantity = 1);

-- ---------------------------------------------------------------------
-- 未处理项（需人工确认，故意不自动执行）：
--   ALTER TABLE ticket_type DROP COLUMN per_user_limit;
--     旧 seed 里「看台票」的 per_user_limit = 2，等于曾经对外承诺「每人 2 张」；
--     限购在库层的真源已是 uk_reg_user_active_session，该列属死字段，但删列前需先与产品/队友确认。
-- ---------------------------------------------------------------------
