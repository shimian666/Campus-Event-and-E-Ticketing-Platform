-- =====================================================================
-- 校园大型活动报名与电子票务平台 —— MySQL 8.0 结构脚本（整合版）
-- 字符集 utf8mb4；业务表带 created_at / updated_at / deleted 逻辑删除标记
-- 幂等设计：全部 CREATE TABLE IF NOT EXISTS，可重复执行
-- 执行方式：spring.sql.init.mode=always（启动自动执行），也可手工 source
--
-- 本版已将原先散落的 ALTER 语句全部内联进建表语句：
--   registration.quantity = 1            -> ck_reg_quantity_one
--   order_item.quantity   = 1            -> ck_item_quantity_one
--   order_item 一单一明细                 -> uk_item_order (order_id)
--   ticket_order 一报名一订单             -> uk_order_registration (registration_id)
--   ticket_order 防重复下单（session_id） -> session_id + active_session + uk_order_user_active_session
--   ticket_type 库存上限                  -> ck_ticket_stock_upper
--   event_session 报名数上限              -> ck_session_booked
--   ticket_type.per_user_limit = 1       -> 该字段已废弃并从表中删除：
--                                           限购在数据库层的真源是 uk_reg_user_active_session，
--                                           per_user_limit 只能恒为 1，属于死字段（详见文末说明）
--
-- 外键策略：全库共 8 条 FOREIGN KEY（fk_ 前缀），只覆盖"结构从属 + 写频率低"的关系：
--   event_info.organizer_id -> sys_user / event_session.{event_id,venue_id}
--   ticket_type.{event_id,session_id} / ticket_order.registration_id
--   order_item.order_id / payment_record.order_id
-- 报名与下单主链路上的 11 条关联（registration.*、ticket_order.{user,event,session_id} 等）
-- 刻意不加外键：抢票时每次插入都要给父行加共享锁，会与扣库存的排他锁抢同一行。
-- 详细取舍见 docs/外键分析.md，存量库补加语句见 sql/foreign_keys.sql。
-- =====================================================================

CREATE TABLE IF NOT EXISTS sys_user
(
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(64)  NOT NULL COMMENT '登录账号',
    password    VARCHAR(128) NOT NULL COMMENT 'BCrypt 密码',
    real_name   VARCHAR(64)           DEFAULT NULL COMMENT '真实姓名',
    student_no  VARCHAR(32)           DEFAULT NULL COMMENT '学号/工号',
    phone       VARCHAR(32)           DEFAULT NULL COMMENT '手机号',
    email       VARCHAR(128)          DEFAULT NULL COMMENT '邮箱',
    role        VARCHAR(24)  NOT NULL DEFAULT 'PARTICIPANT'
        COMMENT '角色：PARTICIPANT 参与者 / ORGANIZER 组织者 / CHECKER 核验员 / ADMIN 平台运营',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常 0 禁用',
    created_at  DATETIME              DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME              DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    UNIQUE KEY uk_user_student_no (student_no),
    KEY idx_user_role (role)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '用户与角色';

CREATE TABLE IF NOT EXISTS venue
(
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    name       VARCHAR(128) NOT NULL COMMENT '场地名称',
    building   VARCHAR(128)          DEFAULT NULL COMMENT '所在楼栋',
    capacity   INT         NOT NULL DEFAULT 0 COMMENT '额定容量',
    created_at DATETIME             DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME             DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted    TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_venue_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '场地（用于场次冲突检测）';

CREATE TABLE IF NOT EXISTS event_info
(
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    title        VARCHAR(200) NOT NULL COMMENT '活动标题',
    cover_url    VARCHAR(512)          DEFAULT NULL COMMENT '封面地址',
    category     VARCHAR(32)  NOT NULL DEFAULT 'LECTURE' COMMENT '分类：LECTURE 讲座 / CONTEST 竞赛 / SHOW 演出 / CLUB 社团',
    tags         VARCHAR(255)          DEFAULT NULL COMMENT '标签，逗号分隔',
    organizer_id BIGINT       NOT NULL COMMENT '发布组织者 sys_user.id',
    summary      VARCHAR(500)          DEFAULT NULL COMMENT '一句话简介',
    description  TEXT COMMENT '活动详情',
    notice       TEXT COMMENT '参与须知',
    venue_name   VARCHAR(128)          DEFAULT NULL COMMENT '主场地名称（冗余展示）',
    start_time   DATETIME     NOT NULL COMMENT '活动开始时间',
    end_time     DATETIME     NOT NULL COMMENT '活动结束时间',
    status       VARCHAR(24)  NOT NULL DEFAULT 'DRAFT'
        COMMENT 'DRAFT 草稿 / PUBLISHED 已发布 / FINISHED 已结束 / CANCELLED 已取消',
    created_at   DATETIME              DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME              DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted      TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_event_category (category),
    KEY idx_event_status_start (status, start_time),
    KEY idx_event_organizer (organizer_id),
    -- 标题前缀索引：检索走 LIKE 'kw%' 或分类+时间组合查询
    KEY idx_event_title (title),
    -- 外键：活动必须归属一个存在的组织者
    CONSTRAINT fk_event_organizer FOREIGN KEY (organizer_id) REFERENCES sys_user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '活动主表';

CREATE TABLE IF NOT EXISTS event_session
(
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    event_id    BIGINT       NOT NULL,
    title       VARCHAR(128) NOT NULL COMMENT '场次名称，如「第一场 19:00」',
    venue_id    BIGINT                DEFAULT NULL COMMENT '场地 id',
    venue_name  VARCHAR(128)          DEFAULT NULL,
    start_time  DATETIME     NOT NULL COMMENT '场次开始',
    end_time    DATETIME     NOT NULL COMMENT '场次结束',
    capacity    INT          NOT NULL DEFAULT 0 COMMENT '场次总名额',
    booked      INT          NOT NULL DEFAULT 0 COMMENT '已报名人数（总量校验）',
    status      VARCHAR(24)  NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN 开放 / CLOSED 关闭 / FINISHED 结束',
    version     INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_at  DATETIME              DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME              DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_session_event (event_id),
    KEY idx_session_venue_time (venue_id, start_time, end_time),
    -- 报名数不超过容量，且不为负（原 ALTER TABLE event_session ADD CONSTRAINT）
    CONSTRAINT ck_session_booked CHECK (booked BETWEEN 0 AND capacity),
    -- 外键：场次必须属于存在的活动；场地可空（NULL 不参与检查）
    CONSTRAINT fk_session_event FOREIGN KEY (event_id) REFERENCES event_info (id),
    CONSTRAINT fk_session_venue FOREIGN KEY (venue_id) REFERENCES venue (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '活动场次';

CREATE TABLE IF NOT EXISTS ticket_type
(
    id              BIGINT         NOT NULL AUTO_INCREMENT,
    event_id        BIGINT         NOT NULL,
    session_id      BIGINT         NOT NULL,
    name            VARCHAR(64)    NOT NULL COMMENT '票种名，如「普通票」「VIP 票」',
    type            VARCHAR(24)    NOT NULL DEFAULT 'FREE'
        COMMENT 'FREE 免费票 / PAID 付费票 / REALNAME 实名票',
    price           DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '票价',
    total_stock     INT            NOT NULL DEFAULT 0 COMMENT '总库存',
    available_stock INT            NOT NULL DEFAULT 0 COMMENT '剩余库存（原子扣减，防超卖核心字段）',
    sale_start      DATETIME                DEFAULT NULL COMMENT '开售时间',
    sale_end        DATETIME                DEFAULT NULL COMMENT '停售时间',
    refundable      TINYINT        NOT NULL DEFAULT 1 COMMENT '是否可退 1/0',
    status          VARCHAR(24)    NOT NULL DEFAULT 'ON_SALE' COMMENT 'ON_SALE / SOLD_OUT / OFFLINE',
    created_at      DATETIME                DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME                DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT        NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_ticket_session (session_id),
    KEY idx_ticket_event (event_id),
    -- 余额永不为负：最后一道数据库级防线
    CONSTRAINT ck_ticket_stock CHECK (available_stock >= 0),
    -- 剩余库存不得超卖到超过总库存（原 ALTER TABLE ticket_type ADD CONSTRAINT）
    CONSTRAINT ck_ticket_stock_upper CHECK (available_stock <= total_stock),
    -- 外键：票种必须同时挂在存在的活动与场次上（挂错场次就是超卖事故）
    CONSTRAINT fk_ticket_event FOREIGN KEY (event_id) REFERENCES event_info (id),
    CONSTRAINT fk_ticket_session FOREIGN KEY (session_id) REFERENCES event_session (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '票种与库存';

CREATE TABLE IF NOT EXISTS registration
(
    id               BIGINT         NOT NULL AUTO_INCREMENT,
    registration_no  VARCHAR(32)    NOT NULL COMMENT '报名编号',
    ticket_code      VARCHAR(64)    NOT NULL COMMENT '电子票唯一码（二维码内容）',
    user_id          BIGINT         NOT NULL,
    event_id         BIGINT         NOT NULL,
    session_id       BIGINT         NOT NULL,
    ticket_id        BIGINT         NOT NULL,
    quantity         INT            NOT NULL DEFAULT 1 COMMENT '报名份数，固定为 1',
    amount           DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    status           VARCHAR(24)    NOT NULL DEFAULT 'REGISTERED'
        COMMENT 'REGISTERED 已报名 / CHECKED_IN 已签到 / CANCELLED 已取消 / REFUNDED 已退票',
    idempotency_key  VARCHAR(64)             DEFAULT NULL COMMENT '幂等键，前端每次提交生成 UUID',
    check_in_time    DATETIME                DEFAULT NULL,
    cancelled_at     DATETIME                DEFAULT NULL,
    version          INT            NOT NULL DEFAULT 0,
    -- 生成列：只有「有效报名」才占用 (user_id, 该列) 的唯一约束。
    -- 取消/退票后本列为 NULL，用户可重新报名同一场次，同时仍能在数据库层杜绝并发重复报名。
    active_session   BIGINT GENERATED ALWAYS AS (
        CASE WHEN status IN ('REGISTERED', 'CHECKED_IN') THEN session_id ELSE NULL END
    ) STORED COMMENT '有效报名标记（唯一约束用）',
    created_at       DATETIME                DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME                DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted          TINYINT        NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_reg_no (registration_no),
    UNIQUE KEY uk_reg_ticket_code (ticket_code),
    UNIQUE KEY uk_reg_idempotency (idempotency_key),
    -- 同一用户同一场次只允许一条有效报名（取消后自动放开）
    UNIQUE KEY uk_reg_user_active_session (user_id, active_session),
    KEY idx_reg_user (user_id),
    KEY idx_reg_event (event_id),
    KEY idx_reg_status (status),
    -- 报名份数固定为 1（原 ALTER TABLE registration ADD CONSTRAINT）
    CONSTRAINT ck_reg_quantity_one CHECK (quantity = 1)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '报名记录与电子票';

CREATE TABLE IF NOT EXISTS ticket_order
(
    id              BIGINT         NOT NULL AUTO_INCREMENT,
    order_no        VARCHAR(32)    NOT NULL,
    user_id         BIGINT         NOT NULL,
    event_id        BIGINT         NOT NULL,
    session_id      BIGINT         NOT NULL COMMENT '下单场次，防重复下单用',
    registration_id BIGINT                  DEFAULT NULL COMMENT '支付成功后回填',
    amount          DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    status          VARCHAR(24)    NOT NULL DEFAULT 'PENDING'
        COMMENT 'PENDING 待支付 / PAID 已支付 / CANCELLED 已取消 / REFUNDED 已退款 / EXPIRED 超时关闭',
    -- 生成列：只有「未结束」的订单才占用 (user_id, 该列) 的唯一约束，
    -- 关闭/退款后本列为 NULL，用户可对同一场次重新下单。
    active_session  BIGINT GENERATED ALWAYS AS (
        CASE WHEN status IN ('PENDING', 'PAID') THEN session_id ELSE NULL END
    ) STORED COMMENT '有效订单标记（唯一约束用）',
    pay_channel     VARCHAR(24)             DEFAULT NULL,
    pay_time        DATETIME                DEFAULT NULL,
    expire_time     DATETIME                DEFAULT NULL COMMENT '超时自动关单时间',
    created_at      DATETIME                DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME                DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT        NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    -- 一报名一订单（registration_id 可为 NULL，MySQL 唯一索引允许多个 NULL）
    UNIQUE KEY uk_order_registration (registration_id),
    -- 同一用户同一场次只允许一笔进行中的订单
    UNIQUE KEY uk_order_user_active_session (user_id, active_session),
    KEY idx_order_user (user_id),
    KEY idx_order_status_expire (status, expire_time),
    -- 外键：回填的报名 id 必须真实存在（NULL 表示尚未支付，不参与检查）
    CONSTRAINT fk_order_registration FOREIGN KEY (registration_id) REFERENCES registration (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '订单（付费票）';

CREATE TABLE IF NOT EXISTS order_item
(
    id          BIGINT         NOT NULL AUTO_INCREMENT,
    order_id    BIGINT         NOT NULL,
    ticket_id   BIGINT         NOT NULL,
    ticket_name VARCHAR(64)    NOT NULL,
    quantity    INT            NOT NULL DEFAULT 1 COMMENT '数量，固定为 1',
    unit_price  DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    subtotal    DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    created_at  DATETIME                DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    -- 一单一明细（原 KEY idx_item_order 升级为唯一键，同时充当 order_id 索引）
    UNIQUE KEY uk_item_order (order_id),
    -- 明细数量固定为 1（原 ALTER TABLE order_item ADD CONSTRAINT）
    CONSTRAINT ck_item_quantity_one CHECK (quantity = 1),
    -- 外键：明细必须挂在存在的订单上
    CONSTRAINT fk_item_order FOREIGN KEY (order_id) REFERENCES ticket_order (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '订单明细';

CREATE TABLE IF NOT EXISTS payment_record
(
    id              BIGINT         NOT NULL AUTO_INCREMENT,
    order_id        BIGINT         NOT NULL,
    payment_no      VARCHAR(64)    NOT NULL COMMENT '模拟支付流水号',
    idempotency_key VARCHAR(64)    NOT NULL COMMENT '支付回调幂等键',
    amount          DECIMAL(10, 2) NOT NULL,
    channel         VARCHAR(24)             DEFAULT NULL,
    status          VARCHAR(24)    NOT NULL COMMENT 'PENDING / SUCCESS / FAILED / REFUNDED',
    fail_reason     VARCHAR(255)            DEFAULT NULL,
    paid_at         DATETIME                DEFAULT NULL,
    -- 生成列：只有「成功/已退款」的支付才占用 order_id 唯一约束。
    -- 一笔订单可以有多条 PENDING / FAILED 的重试流水，但最多只能有一条真正扣到钱的记录；
    -- 写法与 registration / ticket_order 的 active_session 一致。不需要这条加固可整段删除。
    active_order    BIGINT GENERATED ALWAYS AS (
        CASE WHEN status IN ('SUCCESS', 'REFUNDED') THEN order_id ELSE NULL END
    ) STORED COMMENT '有效支付标记（唯一约束用）',
    created_at      DATETIME                DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_pay_no (payment_no),
    UNIQUE KEY uk_pay_idem (idempotency_key),
    -- 一单一成功：防止回调重放/并发回调写两条 SUCCESS（失败流水为 NULL，不互斥）
    UNIQUE KEY uk_pay_active_order (active_order),
    KEY idx_pay_order (order_id),
    KEY idx_pay_status_paid (status, paid_at),
    CONSTRAINT ck_pay_amount CHECK (amount >= 0),
    -- 外键：支付流水必须挂在存在的订单上（对账链路依赖它）
    CONSTRAINT fk_pay_order FOREIGN KEY (order_id) REFERENCES ticket_order (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '支付流水';

CREATE TABLE IF NOT EXISTS check_in_record
(
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    ticket_code     VARCHAR(64) NOT NULL COMMENT '被扫描的票码',
    registration_id BIGINT               DEFAULT NULL COMMENT '匹配到的报名 id，失败为空',
    session_id      BIGINT               DEFAULT NULL,
    checker_id      BIGINT      NOT NULL COMMENT '核验人员',
    result          VARCHAR(24) NOT NULL COMMENT 'SUCCESS / DUPLICATE / INVALID / EXPIRED / WRONG_SESSION',
    message         VARCHAR(255)         DEFAULT NULL,
    device_info     VARCHAR(128)         DEFAULT NULL,
    created_at      DATETIME             DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    -- 一次成功签到只允许一条记录：失败记录 registration_id 为 NULL（MySQL 唯一索引允许多个 NULL）
    UNIQUE KEY uk_checkin_registration (registration_id),
    KEY idx_checkin_ticket (ticket_code),
    KEY idx_checkin_session (session_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '现场核验记录';

CREATE TABLE IF NOT EXISTS notice
(
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT                DEFAULT NULL COMMENT 'NULL 表示广播',
    event_id   BIGINT                DEFAULT NULL,
    type       VARCHAR(24)  NOT NULL COMMENT 'REGISTER_SUCCESS / EVENT_CHANGED / EVENT_REMINDER / REFUND / ORDER_EXPIRED',
    title      VARCHAR(200) NOT NULL,
    content    VARCHAR(1000)         DEFAULT NULL,
    read_flag  TINYINT      NOT NULL DEFAULT 0,
    created_at DATETIME              DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_notice_user_read (user_id, read_flag)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '站内通知';

CREATE TABLE IF NOT EXISTS audit_log
(
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    operator_id BIGINT                DEFAULT NULL,
    action      VARCHAR(64)  NOT NULL,
    target_type VARCHAR(32)           DEFAULT NULL,
    target_id   BIGINT                DEFAULT NULL,
    detail      VARCHAR(1000)         DEFAULT NULL,
    ip          VARCHAR(64)           DEFAULT NULL,
    created_at  DATETIME              DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_action (action),
    KEY idx_audit_operator (operator_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '操作审计';

CREATE TABLE IF NOT EXISTS ai_chat_log
(
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT               DEFAULT NULL,
    session_id VARCHAR(64) NOT NULL COMMENT '前端会话标识',
    question   TEXT,
    answer     TEXT,
    tool_calls VARCHAR(1000)        DEFAULT NULL COMMENT '本轮触发的工具链，逗号分隔',
    latency_ms INT                  DEFAULT NULL,
    created_at DATETIME             DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_ai_user_session (user_id, session_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'AI 智能体会话留痕';

-- =====================================================================
-- 存量库升级提示（本脚本全部是 CREATE TABLE IF NOT EXISTS，不会改动已存在的表）
-- 对已经建过表的库，按顺序执行：
--   ALTER TABLE ticket_type DROP COLUMN per_user_limit;
--   -- 限购已由 uk_reg_user_active_session (user_id, active_session) 保证，
--   -- 每人每场 1 张；报名的 quantity 恒为 1 由 ck_reg_quantity_one 兜底。
-- 若历史 ticket_type 里存在 per_user_limit > 1 的配置（旧 seed 的「看台票」就是 2），
-- 说明那批票曾对外承诺过「每人 2 张」，删字段前先确认没有用户投诉/对账问题。
-- =====================================================================
