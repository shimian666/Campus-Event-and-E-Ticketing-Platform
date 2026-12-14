package com.campus.event.module.order.mapper;

import com.campus.event.module.order.dto.ExpiredOrderRow;
import com.campus.event.module.order.dto.OrderItemRow;
import com.campus.event.module.order.dto.OrderRow;
import com.campus.event.module.order.dto.PaymentRow;
import com.campus.event.module.order.dto.TicketSaleRow;
import com.campus.event.module.order.entity.OrderItem;
import com.campus.event.module.order.entity.PaymentRecord;
import com.campus.event.module.order.entity.TicketOrder;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.exceptions.PersistenceException;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 用内嵌 H2（MODE=MySQL）把 M7 的真实 SQL 跑一遍。
 * <p>
 * 这里验的都是「XML 语法正确」证明不了的东西：
 * <ul>
 *   <li><b>生成列 active_session 的占用与释放</b>：PENDING/PAID 占 (user_id, session_id)，
 *       CANCELLED/EXPIRED/REFUNDED 后变 NULL，同一用户才能重新下单——这是「取消后可再买」的数据库实现；</li>
 *   <li><b>条件更新的影响行数</b>：状态已被别人改过时必须是 0 行，而不是「改了但没变」；</li>
 *   <li><b>库存与名额的边界</b>：available_stock=0 时扣减失败、total_stock 满时回补失败、
 *       booked=0 时减名额失败（这条防的是负数）；</li>
 *   <li><b>支付流水的两层幂等</b>：uk_pay_idem 挡重复回调、uk_pay_active_order 挡第二条成功流水；</li>
 *   <li><b>待关单扫描</b>：只捞 PENDING 且已过期的，PAID 与未到期的一条都不能带出来。</li>
 * </ul>
 * 建表语句只保留 SQL 用到的列，列名与 sql/schema.sql 完全一致；生成列与唯一键照抄。
 * <p>
 * 种子数据刻意让「每个 (user, session) 只有一笔进行中订单」：真实库有
 * uk_order_user_active_session 约束，造出两笔同时有效的订单会插不进去。
 */
class OrderMapperH2Test {

    private static final String ORDER_XML = "mapper/order/OrderMapper.xml";
    private static final String PAY_XML = "mapper/order/PaymentMapper.xml";
    private static final String ORDER_NS = "com.campus.event.module.order.mapper.OrderMapper";
    private static final String PAY_NS = "com.campus.event.module.order.mapper.PaymentMapper";

    /** 用户 15 = 熊步云（两笔订单：31 场待支付、33 场已支付） */
    private static final Long USER = 15L;

    private SqlSessionFactory sqlSessionFactory;

    @BeforeEach
    void setUp() throws Exception {
        UnpooledDataSource dataSource = new UnpooledDataSource("org.h2.Driver",
                "jdbc:h2:mem:order_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");

        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP ALL OBJECTS");

            statement.execute("""
                    CREATE TABLE event_info (
                      id BIGINT PRIMARY KEY,
                      title VARCHAR(200) NOT NULL,
                      cover_url VARCHAR(512),
                      organizer_id BIGINT NOT NULL,
                      status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
                      deleted TINYINT NOT NULL DEFAULT 0
                    )
                    """);
            statement.execute("""
                    CREATE TABLE event_session (
                      id BIGINT PRIMARY KEY,
                      event_id BIGINT NOT NULL,
                      title VARCHAR(128) NOT NULL,
                      venue_name VARCHAR(128),
                      start_time DATETIME NOT NULL,
                      end_time DATETIME NOT NULL,
                      capacity INT NOT NULL DEFAULT 0,
                      booked INT NOT NULL DEFAULT 0,
                      status VARCHAR(24) NOT NULL DEFAULT 'OPEN',
                      version INT NOT NULL DEFAULT 0,
                      deleted TINYINT NOT NULL DEFAULT 0,
                      CONSTRAINT ck_session_booked CHECK (booked BETWEEN 0 AND capacity)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE ticket_type (
                      id BIGINT PRIMARY KEY,
                      event_id BIGINT NOT NULL,
                      session_id BIGINT NOT NULL,
                      name VARCHAR(64) NOT NULL,
                      type VARCHAR(24) NOT NULL DEFAULT 'FREE',
                      price DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                      total_stock INT NOT NULL DEFAULT 0,
                      available_stock INT NOT NULL DEFAULT 0,
                      sale_start DATETIME,
                      sale_end DATETIME,
                      refundable TINYINT NOT NULL DEFAULT 1,
                      status VARCHAR(24) NOT NULL DEFAULT 'ON_SALE',
                      deleted TINYINT NOT NULL DEFAULT 0,
                      CONSTRAINT ck_ticket_stock CHECK (available_stock >= 0),
                      CONSTRAINT ck_ticket_stock_upper CHECK (available_stock <= total_stock)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE registration (
                      id BIGINT PRIMARY KEY,
                      registration_no VARCHAR(32) NOT NULL,
                      ticket_code VARCHAR(64) NOT NULL,
                      user_id BIGINT NOT NULL,
                      event_id BIGINT NOT NULL,
                      session_id BIGINT NOT NULL,
                      ticket_id BIGINT NOT NULL,
                      amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                      status VARCHAR(24) NOT NULL DEFAULT 'REGISTERED',
                      deleted TINYINT NOT NULL DEFAULT 0
                    )
                    """);
            // 生成列与唯一键是本模块的并发防线，必须照抄
            // （MySQL 只允许在 STORED 生成列上建索引，H2 不需要 STORED 关键字）
            statement.execute("""
                    CREATE TABLE ticket_order (
                      id BIGINT AUTO_INCREMENT PRIMARY KEY,
                      order_no VARCHAR(32) NOT NULL,
                      user_id BIGINT NOT NULL,
                      event_id BIGINT NOT NULL,
                      session_id BIGINT NOT NULL,
                      registration_id BIGINT DEFAULT NULL,
                      amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                      status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
                      active_session BIGINT GENERATED ALWAYS AS (
                        CASE WHEN status IN ('PENDING', 'PAID') THEN session_id ELSE NULL END),
                      pay_channel VARCHAR(24),
                      pay_time DATETIME,
                      expire_time DATETIME,
                      created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                      deleted TINYINT NOT NULL DEFAULT 0,
                      CONSTRAINT uk_order_no UNIQUE (order_no),
                      CONSTRAINT uk_order_registration UNIQUE (registration_id),
                      CONSTRAINT uk_order_user_active_session UNIQUE (user_id, active_session)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE order_item (
                      id BIGINT AUTO_INCREMENT PRIMARY KEY,
                      order_id BIGINT NOT NULL,
                      ticket_id BIGINT NOT NULL,
                      ticket_name VARCHAR(64) NOT NULL,
                      quantity INT NOT NULL DEFAULT 1,
                      unit_price DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                      subtotal DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                      CONSTRAINT uk_item_order UNIQUE (order_id)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE payment_record (
                      id BIGINT AUTO_INCREMENT PRIMARY KEY,
                      order_id BIGINT NOT NULL,
                      payment_no VARCHAR(64) NOT NULL,
                      idempotency_key VARCHAR(64) NOT NULL,
                      amount DECIMAL(10,2) NOT NULL,
                      channel VARCHAR(24),
                      status VARCHAR(24) NOT NULL,
                      fail_reason VARCHAR(255),
                      paid_at DATETIME,
                      active_order BIGINT GENERATED ALWAYS AS (
                        CASE WHEN status IN ('SUCCESS', 'REFUNDED') THEN order_id ELSE NULL END),
                      created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                      CONSTRAINT uk_pay_no UNIQUE (payment_no),
                      CONSTRAINT uk_pay_idem UNIQUE (idempotency_key),
                      CONSTRAINT uk_pay_active_order UNIQUE (active_order)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE audit_log (
                      id BIGINT AUTO_INCREMENT PRIMARY KEY,
                      operator_id BIGINT,
                      action VARCHAR(64) NOT NULL,
                      target_type VARCHAR(32),
                      target_id BIGINT,
                      detail VARCHAR(1000),
                      created_at DATETIME DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            // ---------- 数据 ----------
            statement.execute("INSERT INTO event_info (id, title, organizer_id, status) VALUES "
                    + "(21, '人工智能前沿讲座', 2, 'PUBLISHED'),"
                    + "(22, '草稿活动', 2, 'DRAFT')");
            statement.execute("INSERT INTO event_session "
                    + "(id, event_id, title, venue_name, start_time, end_time, capacity, booked, status) VALUES "
                    + "(31, 21, '第一场 19:00', '学术报告厅', TIMESTAMP '2026-12-20 19:00:00', TIMESTAMP '2026-12-20 21:00:00', 100, 40, 'OPEN'),"
                    + "(32, 21, '已关闭场次', '学术报告厅', TIMESTAMP '2026-12-21 14:00:00', TIMESTAMP '2026-12-21 16:00:00', 10, 10, 'CLOSED'),"
                    + "(33, 21, '第二场 14:00', '学术报告厅', TIMESTAMP '2026-12-25 14:00:00', TIMESTAMP '2026-12-25 16:00:00', 50, 10, 'OPEN')");
            statement.execute("INSERT INTO ticket_type "
                    + "(id, event_id, session_id, name, type, price, total_stock, available_stock, refundable, status) VALUES "
                    // 52：付费票，只剩 1 张（用来验售罄）
                    + "(52, 21, 31, 'VIP 票', 'PAID', 68.00, 50, 1, 1, 'ON_SALE'),"
                    // 51：免费票（下单必须被拒）
                    + "(51, 21, 31, '普通票', 'FREE', 0.00, 100, 100, 0, 'ON_SALE'),"
                    + "(53, 21, 33, 'VIP 票', 'PAID', 68.00, 20, 20, 1, 'ON_SALE')");
            statement.execute("INSERT INTO registration "
                    + "(id, registration_no, ticket_code, user_id, event_id, session_id, ticket_id, amount, status) VALUES "
                    + "(209, 'R20261213000209', 'EVT8M2N6R4TC9W1Z5', 18, 21, 31, 52, 68.00, 'REGISTERED'),"
                    + "(210, 'R20261213000210', 'EVTZZZZZZZZZZZZ', 18, 21, 31, 52, 68.00, 'CHECKED_IN'),"
                    + "(211, 'R20261213000211', 'EVTYYYYYYYYYYYY', 15, 21, 33, 53, 68.00, 'REGISTERED')");
            statement.execute("INSERT INTO ticket_order "
                    + "(id, order_no, user_id, event_id, session_id, registration_id, amount, status, expire_time) VALUES "
                    // 77：用户 15，待支付且已过期（关单扫描要捞到它）
                    + "(77, 'O20261213220077', 15, 21, 31, NULL, 68.00, 'PENDING', TIMESTAMP '2026-12-13 21:05:00'),"
                    // 78：用户 16，待支付未过期（不应被关单扫描捞到）
                    + "(78, 'O20261213220078', 16, 21, 31, NULL, 68.00, 'PENDING', TIMESTAMP '2099-12-13 21:05:00'),"
                    // 79：用户 18，已支付，关联报名 209
                    + "(79, 'O20261213220079', 18, 21, 31, 209, 68.00, 'PAID', TIMESTAMP '2026-12-13 21:05:00'),"
                    // 80：用户 17，已取消
                    + "(80, 'O20261213220080', 17, 21, 31, NULL, 68.00, 'CANCELLED', TIMESTAMP '2026-12-13 21:05:00'),"
                    // 81：用户 15，另一场次已支付（「我的订单」多行、排序用）
                    + "(81, 'O20261213220081', 15, 21, 33, 211, 68.00, 'PAID', TIMESTAMP '2026-12-13 21:05:00')");
            statement.execute("INSERT INTO order_item (order_id, ticket_id, ticket_name, quantity, unit_price, subtotal) VALUES "
                    + "(77, 52, 'VIP 票', 1, 68.00, 68.00),"
                    + "(78, 52, 'VIP 票', 1, 68.00, 68.00),"
                    + "(79, 52, 'VIP 票', 1, 68.00, 68.00),"
                    + "(80, 52, 'VIP 票', 1, 68.00, 68.00),"
                    + "(81, 53, 'VIP 票', 1, 68.00, 68.00)");
            statement.execute("INSERT INTO payment_record "
                    + "(order_id, payment_no, idempotency_key, amount, channel, status, paid_at) VALUES "
                    + "(79, 'P20261213205231001', 'cb-79', 68.00, 'MOCK', 'SUCCESS', TIMESTAMP '2026-12-13 20:52:31')");
        }

        Configuration configuration = new Configuration(
                new Environment("h2-test", new JdbcTransactionFactory(), dataSource));
        configuration.setMapUnderscoreToCamelCase(true);
        parse(configuration, ORDER_XML);
        parse(configuration, PAY_XML);
        sqlSessionFactory = new SqlSessionFactoryBuilder().build(configuration);
    }

    private static void parse(Configuration configuration, String resource) throws Exception {
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(resource)) {
            assertNotNull(in, "找不到 " + resource);
            new XMLMapperBuilder(in, configuration, resource, configuration.getSqlFragments()).parse();
        }
    }

    // ============================ 下单前置取数 ============================

    @Test
    @DisplayName("票种取数：一次 JOIN 带出活动/场次/库存/可退标记")
    void selectSaleInfo() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            TicketSaleRow sale = session.selectOne(ORDER_NS + ".selectSaleInfo", 52L);

            assertNotNull(sale);
            assertEquals(21L, sale.getEventId());
            assertEquals(31L, sale.getSessionId());
            assertEquals("VIP 票", sale.getTicketName());
            assertEquals("PAID", sale.getTicketType());
            assertEquals(0, new BigDecimal("68.00").compareTo(sale.getPrice()));
            assertEquals(1, sale.getRefundable(), "退款判定要用它");
            assertEquals("PUBLISHED", sale.getEventStatus());
            assertEquals("OPEN", sale.getSessionStatus());
            assertEquals(40, sale.getBooked());
        }
    }

    @Test
    @DisplayName("票种取数：不存在的票种返回 null（Service 转 40004）")
    void selectSaleInfo_notFound() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertNull(session.selectOne(ORDER_NS + ".selectSaleInfo", 999L));
        }
    }

    // ============================ 进行中订单与生成列 ============================

    @Test
    @DisplayName("进行中订单：PENDING 与 PAID 都算，CANCELLED 不算（与 active_session 口径一致）")
    void selectActiveOrder() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            OrderRow pending = session.selectOne(ORDER_NS + ".selectActiveOrder", params(USER, 31L));
            assertNotNull(pending);
            assertEquals(77L, pending.getId());
            assertEquals("PENDING", pending.getStatus());

            OrderRow paid = session.selectOne(ORDER_NS + ".selectActiveOrder", params(USER, 33L));
            assertNotNull(paid);
            assertEquals(81L, paid.getId());

            assertNull(session.selectOne(ORDER_NS + ".selectActiveOrder", params(17L, 31L)),
                    "已取消的订单不算进行中");
        }
    }

    @Test
    @DisplayName("生成列 active_session：同一用户同一场次只能有一笔进行中订单（并发重复下单被数据库挡住）")
    void generatedColumn_blocksDuplicateActiveOrder() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            // (15, 31) 已有 PENDING 的 77，再插一条必须被 uk_order_user_active_session 拒绝
            assertThrows(PersistenceException.class, () -> {
                insertOrder(session, "O20261213220099", USER, 31L, "PENDING");
                session.commit();
            });
        }
    }

    @Test
    @DisplayName("生成列 active_session：订单终结后释放，同一用户可重新下单")
    void generatedColumn_releasedAfterClose() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            // 把 78（用户 16 的 PENDING）取消后，用户 16 应该能再下一单
            assertEquals(1, session.update(ORDER_NS + ".updateStatus",
                    statusParams(78L, "PENDING", "CANCELLED")));
            insertOrder(session, "O20261213220100", 16L, 31L, "PENDING");
            session.commit();

            OrderRow active = session.selectOne(ORDER_NS + ".selectActiveOrder", params(16L, 31L));
            assertNotNull(active);
            assertEquals("O20261213220100", active.getOrderNo());
        }
    }

    // ============================ 条件更新 ============================

    @Test
    @DisplayName("状态流转：只有当前状态等于上一状态时才影响 1 行（并发安全的核心）")
    void updateStatus_conditional() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertEquals(1, session.update(ORDER_NS + ".updateStatus",
                    statusParams(77L, "PENDING", "CANCELLED")));
            assertEquals(0, session.update(ORDER_NS + ".updateStatus",
                    statusParams(77L, "PENDING", "EXPIRED")), "同一状态只能流转一次");
        }
    }

    @Test
    @DisplayName("支付回填：PENDING→PAID 才写 registration_id，已支付的订单再来一次影响 0 行")
    void markPaid_conditional() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertEquals(1, session.update(ORDER_NS + ".markPaid", paidParams(77L, 210L)));
            assertEquals(0, session.update(ORDER_NS + ".markPaid", paidParams(77L, 210L)),
                    "重复支付必须影响 0 行");

            OrderRow row = session.selectOne(ORDER_NS + ".selectRowById", 77L);
            assertEquals("PAID", row.getStatus());
            assertEquals(210L, row.getRegistrationId());
            assertEquals("EVTZZZZZZZZZZZZ", row.getTicketCode(), "详情要能带出票码");
            assertNotNull(row.getPayTime());
        }
    }

    // ============================ 库存与名额 ============================

    @Test
    @DisplayName("扣库存：只剩 1 张时第一次成功、第二次失败（影响 0 行即售罄）")
    void decreaseStock_boundary() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertEquals(1, session.update(ORDER_NS + ".decreaseStock", 52L));
            assertEquals(0, session.update(ORDER_NS + ".decreaseStock", 52L), "库存为 0 时不能再扣");
            TicketSaleRow sale = session.selectOne(ORDER_NS + ".selectSaleInfo", 52L);
            assertEquals(0, sale.getAvailableStock());
        }
    }

    @Test
    @DisplayName("回补库存：不得超过 total_stock（ck_ticket_stock_upper 的第二道防线）")
    void increaseStock_boundary() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            // 51 号票 available=100、total=100 已满，回补必须失败
            assertEquals(0, session.update(ORDER_NS + ".increaseStock", 51L));
            // 52 号票 available=1、total=50，可以回补
            assertEquals(1, session.update(ORDER_NS + ".increaseStock", 52L));
            TicketSaleRow sale = session.selectOne(ORDER_NS + ".selectSaleInfo", 52L);
            assertEquals(2, sale.getAvailableStock());
        }
    }

    @Test
    @DisplayName("名额：占满后（或场次已关闭）再占失败；booked=0 时不能减到负数")
    void booked_boundary() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            // 32 号场次 capacity=10 booked=10 且已 CLOSED：两个条件都不满足
            assertEquals(0, session.update(ORDER_NS + ".increaseBooked", 32L));

            // 31 号场次 booked=40 → 减两次到 38 → 反复减到 0 后再减必须失败
            assertEquals(1, session.update(ORDER_NS + ".decreaseBooked", 31L));
            for (int i = 0; i < 39; i++) {
                session.update(ORDER_NS + ".decreaseBooked", 31L);
            }
            assertEquals(0, session.update(ORDER_NS + ".decreaseBooked", 31L),
                    "booked > 0 才允许减，防止计数打成负数");
        }
    }

    // ============================ 关单扫描 ============================

    @Test
    @DisplayName("待关单扫描：只捞 PENDING 且已过期的，PAID / 未到期 / 已取消的一条都不能带出来")
    void selectExpired() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            Map<String, Object> params = new HashMap<>();
            params.put("now", LocalDateTime.of(2026, 12, 14, 12, 0));
            params.put("limit", 100);

            List<ExpiredOrderRow> rows = session.selectList(ORDER_NS + ".selectExpired", params);

            assertEquals(1, rows.size(), "只有 77 已过期；78 未到期、79/81 已支付、80 已取消");
            ExpiredOrderRow row = rows.get(0);
            assertEquals(77L, row.getId());
            assertEquals(USER, row.getUserId());
            assertEquals(52L, row.getTicketTypeId(), "回补库存要靠 order_item 带出票种 id");
            assertNotNull(row.getExpireTime());
        }
    }

    // ============================ 分页 ============================

    @Test
    @DisplayName("我的订单：total 与 records 共用同一套过滤条件；status 为空表示全部")
    void myOrders_filterAndPage() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            Long total = session.selectOne(ORDER_NS + ".countMy", listParams(USER, ""));
            assertEquals(2L, total);
            Long pending = session.selectOne(ORDER_NS + ".countMy", listParams(USER, "PENDING"));
            assertEquals(1L, pending);

            List<OrderRow> rows = session.selectList(ORDER_NS + ".selectMyPage", listParams(USER, ""));
            assertEquals(2, rows.size());
            assertEquals(81L, rows.get(0).getId(), "场次 33 在 12-25，按开场时间倒序排在前");
            assertEquals("人工智能前沿讲座", rows.get(0).getEventTitle());
            assertEquals("VIP 票", rows.get(0).getTicketTypeName(), "票名来自 order_item 快照");
            assertEquals("REGISTERED", rows.get(0).getRegistrationStatus());
            assertEquals("EVTYYYYYYYYYYYY", rows.get(0).getTicketCode());
        }
    }

    // ============================ 支付流水幂等 ============================

    @Test
    @DisplayName("支付流水：uk_pay_idem 挡住同一幂等键的重复写入（回调重复投递的第一层）")
    void payment_idempotencyKeyUnique() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            PaymentRecord record = newPayment(78L, "P20261214000000001", "cb-79", "PENDING", null);

            assertThrows(PersistenceException.class, () -> {
                session.insert(PAY_NS + ".insertPayment", record);
                session.commit();
            }, "cb-79 已被 79 号订单占用");
        }
    }

    @Test
    @DisplayName("支付流水：同一订单第二条 SUCCESS 被 uk_pay_active_order 拒绝（一单一成功）")
    void payment_singleSuccessPerOrder() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            // 79 号订单已有一条 SUCCESS，再插一条 SUCCESS 必须失败
            PaymentRecord second = newPayment(79L, "P20261214000000002", "cb-79-second", "SUCCESS", null);

            assertThrows(PersistenceException.class, () -> {
                session.insert(PAY_NS + ".insertPayment", second);
                session.commit();
            });
        }
    }

    @Test
    @DisplayName("支付流水：失败记录不占唯一键，同一订单可以有多次失败重试")
    void payment_failedRecordsDoNotOccupyUniqueKey() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            session.insert(PAY_NS + ".insertPayment",
                    newPayment(78L, "P20261214000000003", "cb-78-a", "FAILED", "银行卡余额不足"));
            session.insert(PAY_NS + ".insertPayment",
                    newPayment(78L, "P20261214000000004", "cb-78-b", "FAILED", "超时"));
            session.commit();

            List<PaymentRow> rows = session.selectList(PAY_NS + ".selectByOrderId", 78L);
            assertEquals(2, rows.size(), "active_order 为 NULL 时不互斥");
            assertEquals("FAILED", rows.get(0).getStatus());
            assertEquals(78L, rows.get(0).getOrderId());
            assertNotNull(rows.get(0).getFailReason());
        }
    }

    @Test
    @DisplayName("退款：把 SUCCESS 改成 REFUNDED，仍占 uk_pay_active_order，countRefunded 能数到")
    void payment_refundFlow() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertEquals(1, session.update(PAY_NS + ".markRefunded", 79L));
            assertEquals(0, session.update(PAY_NS + ".markRefunded", 79L), "只能退一次");
            Long refunded = session.selectOne(PAY_NS + ".countRefunded", 79L);
            assertEquals(1L, refunded);

            // 退款后订单终结，同一用户重新下单是合法路径（生成列释放）
            assertEquals(1, session.update(ORDER_NS + ".updateStatus",
                    statusParams(79L, "PAID", "REFUNDED")));
            insertOrder(session, "O20261213220101", 18L, 31L, "PENDING");
            session.commit();
        }
    }

    @Test
    @DisplayName("支付流水：按幂等键与流水号都能查到（回调去重要用）")
    void payment_selectByKeys() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            PaymentRow byIdem = session.selectOne(PAY_NS + ".selectByIdempotencyKey", "cb-79");
            assertNotNull(byIdem);
            assertEquals(79L, byIdem.getOrderId());

            PaymentRow byNo = session.selectOne(PAY_NS + ".selectByPaymentNo", "P20261213205231001");
            assertNotNull(byNo);
            assertEquals("SUCCESS", byNo.getStatus());
            assertNotNull(byNo.getPaidAt());

            assertNull(session.selectOne(PAY_NS + ".selectByIdempotencyKey", "NOT-EXIST"));
        }
    }

    @Test
    @DisplayName("明细快照：同一订单只有一条明细（uk_item_order），票名与单价来自成交时")
    void orderItem_snapshot() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<OrderItemRow> items = session.selectList(ORDER_NS + ".selectItems", 79L);
            assertEquals(1, items.size());
            assertEquals("VIP 票", items.get(0).getTicketName());
            assertEquals(0, new BigDecimal("68.00").compareTo(items.get(0).getUnitPrice()));
            assertEquals(0, new BigDecimal("68.00").compareTo(items.get(0).getSubtotal()));

            OrderItem duplicate = new OrderItem();
            duplicate.setOrderId(79L);
            duplicate.setTicketId(52L);
            duplicate.setTicketName("VIP 票");
            duplicate.setQuantity(1);
            duplicate.setUnitPrice(new BigDecimal("68.00"));
            duplicate.setSubtotal(new BigDecimal("68.00"));
            assertThrows(PersistenceException.class, () -> {
                session.insert(ORDER_NS + ".insertItem", duplicate);
                session.commit();
            }, "一单一明细");
        }
    }

    @Test
    @DisplayName("审计：退款要留一条 TICKET_REFUND，target 指向订单")
    void insertAuditLog() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            Map<String, Object> params = new HashMap<>();
            params.put("operatorId", USER);
            params.put("action", "TICKET_REFUND");
            params.put("targetType", "ORDER");
            params.put("targetId", 79L);
            params.put("detail", "{\"amount\":\"68.00\",\"reason\":\"用户申请\"}");

            assertEquals(1, session.insert(ORDER_NS + ".insertAuditLog", params));
            session.commit();
        }
    }

    // ============================ 工具 ============================

    private void insertOrder(SqlSession session, String orderNo, Long userId, Long sessionId, String status) {
        TicketOrder order = new TicketOrder();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setEventId(21L);
        order.setSessionId(sessionId);
        order.setAmount(new BigDecimal("68.00"));
        order.setStatus(status);
        order.setExpireTime(LocalDateTime.now().plusMinutes(15));
        session.insert(ORDER_NS + ".insertOrder", order);
    }

    private PaymentRecord newPayment(Long orderId, String paymentNo, String idemKey,
                                     String status, String failReason) {
        PaymentRecord record = new PaymentRecord();
        record.setOrderId(orderId);
        record.setPaymentNo(paymentNo);
        record.setIdempotencyKey(idemKey);
        record.setAmount(new BigDecimal("68.00"));
        record.setChannel("MOCK");
        record.setStatus(status);
        record.setFailReason(failReason);
        record.setPaidAt("SUCCESS".equals(status) ? LocalDateTime.now() : null);
        return record;
    }

    private static Map<String, Object> params(Long userId, Long sessionId) {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", userId);
        params.put("sessionId", sessionId);
        return params;
    }

    private static Map<String, Object> statusParams(Long id, String fromStatus, String toStatus) {
        Map<String, Object> params = new HashMap<>();
        params.put("id", id);
        params.put("fromStatus", fromStatus);
        params.put("toStatus", toStatus);
        return params;
    }

    private static Map<String, Object> paidParams(Long id, Long registrationId) {
        Map<String, Object> params = new HashMap<>();
        params.put("id", id);
        params.put("payChannel", "MOCK");
        params.put("payTime", LocalDateTime.now());
        params.put("registrationId", registrationId);
        return params;
    }

    private static Map<String, Object> listParams(Long userId, String status) {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", userId);
        params.put("status", status);
        params.put("offset", 0);
        params.put("size", 10);
        return params;
    }
}
