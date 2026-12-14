package com.campus.event.module.registration.mapper;

import com.campus.event.module.registration.dto.CheckinRecordBriefRow;
import com.campus.event.module.registration.dto.EventRegistrationRow;
import com.campus.event.module.registration.dto.RegistrationRow;
import com.campus.event.module.registration.dto.RegistrationSaleRow;
import com.campus.event.module.registration.dto.TicketHolderRow;
import com.campus.event.module.registration.entity.Registration;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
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
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 用内嵌 H2（MODE=MySQL）把 M6 的 SQL 真跑一遍。
 * <p>
 * 覆盖的是「XML 语法合法」证明不了的东西：
 * <ul>
 *   <li>三表 JOIN 的列别名是否冲突、scope 的互补切分是否不重不漏、LIMIT/OFFSET 是否有效；</li>
 *   <li>四条原子 UPDATE 的<b>条件语义</b>——库存扣到 0 之后必须影响 0 行，
 *       这是「不超卖」的唯一保证，靠 Java 里的 if 证明不了；</li>
 *   <li>markCancelled 的 user_id 条件按需拼接（本人 / ADMIN 代取消）；</li>
 *   <li>核验记录按票码查能带回失败记录（registration_id 为 NULL 的那些）。</li>
 * </ul>
 * 建表语句只保留 SQL 真正用到的列（H2 不支持 MySQL 的 STORED 生成列语法），
 * 列名与 sql/schema.sql 完全一致。
 */
class RegistrationMapperH2Test {

    private static final String RESOURCE = "mapper/registration/RegistrationMapper.xml";
    private static final String NS = "com.campus.event.module.registration.mapper.RegistrationMapper";

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 16, 0, 0);
    private static final LocalDateTime FUTURE_START = NOW.plusDays(6);
    private static final LocalDateTime FUTURE_END = FUTURE_START.plusHours(2);
    private static final LocalDateTime PAST_START = NOW.minusDays(1);
    private static final LocalDateTime PAST_END = PAST_START.plusHours(2);

    private SqlSessionFactory sqlSessionFactory;

    @BeforeEach
    void setUp() throws Exception {
        UnpooledDataSource dataSource = new UnpooledDataSource("org.h2.Driver",
                "jdbc:h2:mem:reg_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");

        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP ALL OBJECTS");
            statement.execute("""
                    CREATE TABLE event_info (
                      id BIGINT PRIMARY KEY,
                      title VARCHAR(200) NOT NULL,
                      cover_url VARCHAR(512),
                      notice TEXT,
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
                      deleted TINYINT NOT NULL DEFAULT 0
                    )
                    """);
            statement.execute("""
                    CREATE TABLE ticket_type (
                      id BIGINT PRIMARY KEY,
                      event_id BIGINT NOT NULL,
                      session_id BIGINT NOT NULL,
                      name VARCHAR(64) NOT NULL,
                      type VARCHAR(24) NOT NULL,
                      price DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                      total_stock INT NOT NULL DEFAULT 0,
                      available_stock INT NOT NULL DEFAULT 0,
                      sale_start DATETIME,
                      sale_end DATETIME,
                      refundable TINYINT NOT NULL DEFAULT 1,
                      status VARCHAR(24) NOT NULL DEFAULT 'ON_SALE',
                      deleted TINYINT NOT NULL DEFAULT 0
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
                      quantity INT NOT NULL DEFAULT 1,
                      amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                      status VARCHAR(24) NOT NULL DEFAULT 'REGISTERED',
                      idempotency_key VARCHAR(64),
                      check_in_time DATETIME,
                      cancelled_at DATETIME,
                      version INT NOT NULL DEFAULT 0,
                      created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                      deleted TINYINT NOT NULL DEFAULT 0
                    )
                    """);
            statement.execute("""
                    CREATE TABLE sys_user (
                      id BIGINT PRIMARY KEY,
                      real_name VARCHAR(64),
                      student_no VARCHAR(32),
                      deleted TINYINT NOT NULL DEFAULT 0
                    )
                    """);
            statement.execute("""
                    CREATE TABLE check_in_record (
                      id BIGINT PRIMARY KEY,
                      ticket_code VARCHAR(64) NOT NULL,
                      registration_id BIGINT,
                      session_id BIGINT,
                      checker_id BIGINT NOT NULL,
                      result VARCHAR(24) NOT NULL,
                      message VARCHAR(255),
                      device_info VARCHAR(128),
                      created_at DATETIME DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
            statement.execute("""
                    CREATE TABLE ticket_order (
                      id BIGINT PRIMARY KEY,
                      registration_id BIGINT
                    )
                    """);

            // ---------- 基础数据：一场未来活动、一场已开场活动 ----------
            statement.execute("INSERT INTO sys_user (id, real_name, student_no) VALUES "
                    + "(4, '熊步云', '2024720439'), (2, '王组织', 'T001'), "
                    + "(15, '李同学', '2024720001'), (9, '张三', 'STAFF01')");
            statement.execute("INSERT INTO event_info (id, title, cover_url, notice, organizer_id, status) VALUES "
                    + "(21, '人工智能前沿讲座', '/static/202612/ai.png', '请提前 15 分钟入场，需携带校园卡', 2, 'PUBLISHED'),"
                    + "(23, '草稿活动', NULL, NULL, 2, 'DRAFT')");
            // 已删除的活动：票夹里绝不能出现
            statement.execute("INSERT INTO event_info (id, title, organizer_id, status, deleted) VALUES "
                    + "(22, '已删除活动', 2, 'PUBLISHED', 1)");
            statement.execute("INSERT INTO event_session "
                    + "(id, event_id, title, venue_name, start_time, end_time, capacity, booked, status) VALUES "
                    + "(31, 21, '第一场 19:00', '学术报告厅', TIMESTAMP '2026-12-20 19:00:00', TIMESTAMP '2026-12-20 21:00:00', 100, 10, 'OPEN'),"
                    + "(32, 21, '第二场 14:00', '体育馆', TIMESTAMP '2026-12-13 14:00:00', TIMESTAMP '2026-12-13 16:00:00', 100, 5, 'OPEN'),"
                    + "(33, 21, '已关闭场次', '体育馆', TIMESTAMP '2026-12-20 09:00:00', TIMESTAMP '2026-12-20 11:00:00', 50, 50, 'CLOSED')");
            statement.execute("INSERT INTO ticket_type "
                    + "(id, event_id, session_id, name, type, price, total_stock, available_stock, "
                    + " sale_start, sale_end, refundable, status) VALUES "
                    // 正常可报的免费票
                    + "(51, 21, 31, '普通票', 'FREE', 0.00, 100, 90, "
                    + "  TIMESTAMP '2026-12-01 00:00:00', TIMESTAMP '2026-12-19 00:00:00', 1, 'ON_SALE'),"
                    // 付费票
                    + "(52, 21, 31, 'VIP 票', 'PAID', 68.00, 50, 40, NULL, NULL, 0, 'ON_SALE'),"
                    // 挂在另一场次的票：用于 40005
                    + "(53, 21, 32, '普通票', 'FREE', 0.00, 100, 100, NULL, NULL, 1, 'ON_SALE'),"
                    // 已下架
                    + "(54, 21, 31, '下架票', 'FREE', 0.00, 10, 10, NULL, NULL, 1, 'OFFLINE')");
            statement.execute("INSERT INTO registration "
                    + "(id, registration_no, ticket_code, user_id, event_id, session_id, ticket_id, quantity, amount, "
                    + " status, idempotency_key, created_at) VALUES "
                    + "(208, 'R20261213000208', 'EVT7K3M9Q2XB5N8', 4, 21, 31, 51, 1, 0.00, 'REGISTERED', 'idem-208', TIMESTAMP '2026-12-13 20:40:12'),"
                    + "(209, 'R20261213000209', 'EVTBOX8N4K2M7Q3P', 4, 21, 32, 51, 1, 0.00, 'REGISTERED', NULL, TIMESTAMP '2026-12-13 20:41:00'),"
                    // 别人的报名：按 user_id 过滤后不能出现
                    + "(210, 'R20261213000210', 'EVTZZ99Y8X7W6V5', 15, 21, 31, 51, 1, 0.00, 'REGISTERED', NULL, TIMESTAMP '2026-12-13 20:42:00'),"
                    // 逻辑删除：不能出现
                    + "(211, 'R20261213000211', 'EVTDEL000000000', 4, 21, 31, 51, 1, 0.00, 'REGISTERED', NULL, TIMESTAMP '2026-12-13 20:43:00'),"
                    // 已取消：默认不过滤状态，但按 status 筛选时能命中
                    + "(212, 'R20261213000212', 'EVTCAN000000000', 4, 21, 31, 51, 1, 0.00, 'CANCELLED', NULL, TIMESTAMP '2026-12-13 20:44:00')");
            statement.execute("UPDATE registration SET deleted = 1 WHERE id = 211");

            // 核验记录：成功一条（registration_id=208）+ 失败一条（registration_id 为 NULL，同票码）
            statement.execute("INSERT INTO check_in_record "
                    + "(id, ticket_code, registration_id, session_id, checker_id, result, message, created_at) VALUES "
                    + "(901, 'EVT7K3M9Q2XB5N8', 208, 31, 9, 'SUCCESS', '核验成功，请入场', TIMESTAMP '2026-12-20 18:52:10'),"
                    + "(900, 'EVT7K3M9Q2XB5N8', NULL, 31, 9, 'EXPIRED', '不在可入场时间内', TIMESTAMP '2026-12-20 18:10:00')");
            // 付费票的订单：用于取消时带 orderId
            statement.execute("INSERT INTO ticket_order (id, registration_id) VALUES (77, 208)");
        }

        Environment environment = new Environment("h2-test", new JdbcTransactionFactory(), dataSource);
        Configuration configuration = new Configuration(environment);
        configuration.setMapUnderscoreToCamelCase(true);

        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(RESOURCE)) {
            assertNotNull(in, "找不到 " + RESOURCE);
            new XMLMapperBuilder(in, configuration, RESOURCE, configuration.getSqlFragments()).parse();
        }
        sqlSessionFactory = new SqlSessionFactoryBuilder().build(configuration);
    }

    private Map<String, Object> myParams(String status, String scope) {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", 4L);
        params.put("status", status);
        params.put("scope", scope);
        params.put("now", NOW);
        params.put("offset", 0);
        params.put("size", 10);
        return params;
    }

    /**
     * 读一个标量。
     * <p>
     * 必须走 {@code session.getConnection()} 而不是 {@code session.selectOne(sql)}：
     * SqlSession 只认 statement id，传裸 SQL 会报「Mapped Statements collection does not contain value」。
     * 用同一个 Connection 才能看到本会话里尚未提交的 UPDATE 结果。
     */
    private int queryInt(SqlSession session, String sql) throws Exception {
        try (Statement statement = session.getConnection().createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            assertTrue(resultSet.next(), "查询无结果：" + sql);
            return resultSet.getInt(1);
        }
    }

    /** 执行一条裸 SQL（仅测试里用来构造前置状态，业务代码不允许出现裸 SQL） */
    private void execute(SqlSession session, String sql) throws Exception {
        try (Statement statement = session.getConnection().createStatement()) {
            statement.execute(sql);
        }
        // 裸 SQL 绕过了 MyBatis，一级缓存不会自动失效；不清掉的话后续 selectOne 会拿到改之前的结果
        session.clearCache();
    }

    // ==================================================================
    // 票夹 / 详情
    // ==================================================================

    @Test
    @DisplayName("票夹 upcoming：只出未开场的，且带出活动/场次/票种三张表的字段")
    void selectMyPage_upcoming() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<RegistrationRow> rows = session.selectList(NS + ".selectMyPage", myParams(null, "upcoming"));

            // 用户 4 未删除的报名共 3 条：208（未来场次）、212（未来场次，已取消）、209（已结束场次）
            assertEquals(2, rows.size(), "upcoming 应含 208 与 212，排除已开场的 209");
            RegistrationRow row = rows.get(0);
            assertEquals(208L, row.getId(), "同场次按 id 升序，208 在前");
            assertEquals("R20261213000208", row.getRegistrationNo());
            assertEquals("人工智能前沿讲座", row.getEventTitle());
            assertEquals("/static/202612/ai.png", row.getCoverUrl());
            assertEquals("第一场 19:00", row.getSessionTitle());
            assertEquals("学术报告厅", row.getVenueName());
            assertEquals("普通票", row.getTicketTypeName());
            assertEquals("FREE", row.getTicketType());
            assertEquals(1, row.getRefundable());
            assertEquals("REGISTERED", row.getStatus());
            assertEquals(0, row.getAmount().compareTo(new java.math.BigDecimal("0.00")));
        }
    }

    @Test
    @DisplayName("票夹 scope 互补：upcoming + past 的条数 == all 的条数")
    void scopeIsComplementary() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            long upcoming = session.selectOne(NS + ".countMy", myParams(null, "upcoming"));
            long past = session.selectOne(NS + ".countMy", myParams(null, "past"));
            long all = session.selectOne(NS + ".countMy", myParams(null, "all"));

            // 用户 4 的未删除报名：208(未来)、209(已开场)、212(已取消但从未来场次) => upcoming 2, past 1
            assertEquals(2, upcoming, "208 与 212 都在未来场次 31");
            assertEquals(1, past, "209 在已结束场次 32");
            assertEquals(3, all);
            assertEquals(all, upcoming + past, "两个互补集合必须不重不漏");
        }
    }

    @Test
    @DisplayName("票夹按状态筛选：CANCELLED 只命中 212")
    void selectMyPage_byStatus() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<RegistrationRow> cancelled = session.selectList(NS + ".selectMyPage", myParams("CANCELLED", "all"));
            assertEquals(1, cancelled.size());
            assertEquals(212L, cancelled.get(0).getId());
            assertEquals("CANCELLED", cancelled.get(0).getStatus());
        }
    }

    @Test
    @DisplayName("票夹排序：upcoming 按开场时间升序，同场次再按 id 升序")
    void selectMyPage_orderedByStartTimeAsc() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<RegistrationRow> rows = session.selectList(NS + ".selectMyPage", myParams(null, "upcoming"));
            assertEquals(2, rows.size());
            // 208 与 212 挂在同一个场次，start_time 相同 → 由 ORDER BY 的第二列 r.id 决定先后
            assertEquals(208L, rows.get(0).getId());
            assertEquals(212L, rows.get(1).getId());
        }
    }

    @Test
    @DisplayName("票夹分页：size=1 时只返回一条，但 countMy 仍是全量")
    void selectMyPage_paging() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            Map<String, Object> params = myParams(null, "all");
            params.put("size", 1);
            params.put("offset", 1);
            List<RegistrationRow> rows = session.selectList(NS + ".selectMyPage", params);
            assertEquals(1, rows.size(), "LIMIT 1 OFFSET 1 应取第二条");

            long total = session.selectOne(NS + ".countMy", myParams(null, "all"));
            assertEquals(3, total, "total 不受分页参数影响");
        }
    }

    @Test
    @DisplayName("详情：带出组织者 id、参与须知与持票人信息（票面脱敏用）")
    void selectDetailById() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            RegistrationRow row = session.selectOne(NS + ".selectDetailById", 208L);
            assertNotNull(row);
            assertEquals(2L, row.getOrganizerId(), "ORGANIZER 归属校验依赖它");
            assertEquals("请提前 15 分钟入场，需携带校园卡", row.getEventNotice());
            assertEquals("熊步云", row.getRealName());
            assertEquals("2024720439", row.getStudentNo());
            assertEquals("EVT7K3M9Q2XB5N8", row.getTicketCode());
        }
    }

    @Test
    @DisplayName("详情：不存在的 id 返回 null（Service 转 50002）")
    void selectDetailById_notFound() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertNull(session.selectOne(NS + ".selectDetailById", 999L));
            // 逻辑删除的也查不到
            assertNull(session.selectOne(NS + ".selectDetailById", 211L));
        }
    }

    // ==================================================================
    // 提交报名前置（文档 9.5）
    // ==================================================================

    @Test
    @DisplayName("selectSaleRow：一次带出场次 + 活动 + 票种，票种挂的场次也要取出来")
    void selectSaleRow_ok() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            Map<String, Object> params = Map.of("sessionId", 31L, "ticketTypeId", 51L);
            RegistrationSaleRow sale = session.selectOne(NS + ".selectSaleRow", params);

            assertNotNull(sale);
            assertEquals(31L, sale.getSessionId());
            assertEquals("OPEN", sale.getSessionStatus());
            assertEquals(100, sale.getCapacity());
            assertEquals(10, sale.getBooked());
            assertEquals(21L, sale.getEventId());
            assertEquals("PUBLISHED", sale.getEventStatus());
            assertEquals(2L, sale.getOrganizerId());
            assertEquals(51L, sale.getTicketId());
            assertEquals(31L, sale.getTicketSessionId(), "用于 40005 的判定");
            assertEquals("FREE", sale.getTicketType());
            assertEquals(90, sale.getAvailableStock());
            assertEquals(1, sale.getRefundable());
        }
    }

    @Test
    @DisplayName("selectSaleRow：票种 id 错时 ticketId 为 null（→ 40001），不能连场次一起查不到")
    void selectSaleRow_ticketNotFound() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            RegistrationSaleRow sale = session.selectOne(NS + ".selectSaleRow",
                    Map.of("sessionId", 31L, "ticketTypeId", 999L));

            assertNotNull(sale, "场次存在就必须返回行，否则 Service 会误报 30005");
            assertNull(sale.getTicketId(), "票种 LEFT JOIN 未命中");
            assertEquals(31L, sale.getSessionId());
        }
    }

    @Test
    @DisplayName("selectSaleRow：场次不存在返回 null（→ 30005）")
    void selectSaleRow_sessionNotFound() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertNull(session.selectOne(NS + ".selectSaleRow",
                    Map.of("sessionId", 999L, "ticketTypeId", 51L)));
        }
    }

    @Test
    @DisplayName("selectByIdempotencyKey：命中返回整条实体，未命中 null")
    void selectByIdempotencyKey() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            Registration hit = session.selectOne(NS + ".selectByIdempotencyKey", "idem-208");
            assertNotNull(hit);
            assertEquals(208L, hit.getId());
            assertEquals(4L, hit.getUserId());

            assertNull(session.selectOne(NS + ".selectByIdempotencyKey", "not-exist"));
        }
    }

    @Test
    @DisplayName("selectActiveRegistrationId：只认 REGISTERED/CHECKED_IN，已取消的不算重复")
    void selectActiveRegistrationId() throws Exception {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            // 208 是 REGISTERED → 命中
            assertEquals(208L, session.<Long>selectOne(NS + ".selectActiveRegistrationId",
                    Map.of("userId", 4L, "sessionId", 31L)));
            // 用户 15 在 31 场次有 210
            assertEquals(210L, session.<Long>selectOne(NS + ".selectActiveRegistrationId",
                    Map.of("userId", 15L, "sessionId", 31L)));
            // 用户 15 在 32 场次没有报名
            assertNull(session.selectOne(NS + ".selectActiveRegistrationId",
                    Map.of("userId", 15L, "sessionId", 32L)));

            // 把 208 也改成 CANCELLED：此时用户 4 在 31 场次只剩两条已取消记录，
            // 必须查不到「有效报名」，用户才能重新报名（文档 9.6）
            execute(session, "UPDATE registration SET status = 'CANCELLED' WHERE id = 208");
            assertNull(session.selectOne(NS + ".selectActiveRegistrationId",
                    Map.of("userId", 4L, "sessionId", 31L)), "已取消的记录不能挡住重新报名");
            session.rollback();
        }
    }

    @Test
    @DisplayName("selectHolder：取到姓名与学号；不存在返回 null")
    void selectHolder() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            TicketHolderRow holder = session.selectOne(NS + ".selectHolder", 4L);
            assertNotNull(holder);
            assertEquals("熊步云", holder.getRealName());
            assertEquals("2024720439", holder.getStudentNo());

            assertNull(session.selectOne(NS + ".selectHolder", 999L));
        }
    }

    // ==================================================================
    // 库存与名额：条件更新的语义（不超卖的唯一保证）
    // ==================================================================

    @Test
    @DisplayName("decreaseStock：有余量影响 1 行，扣到 0 后再扣影响 0 行")
    void decreaseStock_isConditional() throws Exception {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            // 54 号票余量 10：扣一次剩 9
            assertEquals(1, session.update(NS + ".decreaseStock", Map.of("ticketId", 54L)));
            assertEquals(9, queryInt(session, "SELECT available_stock FROM ticket_type WHERE id = 54"));

            // 继续扣到 0（9 次）
            for (int i = 0; i < 9; i++) {
                assertEquals(1, session.update(NS + ".decreaseStock", Map.of("ticketId", 54L)));
            }
            assertEquals(0, queryInt(session, "SELECT available_stock FROM ticket_type WHERE id = 54"));
            assertEquals(0, session.update(NS + ".decreaseStock", Map.of("ticketId", 54L)),
                    "余量为 0 时必须影响 0 行，这是不超卖的唯一保证");
            session.rollback();
        }
    }

    @Test
    @DisplayName("increaseStock：未到 total_stock 可回补，到了就影响 0 行（不超上限）")
    void increaseStock_isConditional() throws Exception {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            // 53 号票 available == total == 100 → 已经满了，回补必须失败
            assertEquals(0, session.update(NS + ".increaseStock", Map.of("ticketId", 53L)),
                    "available_stock = total_stock 时不能再加");
            // 51 号票 90/100 → 可以加
            assertEquals(1, session.update(NS + ".increaseStock", Map.of("ticketId", 51L)));
            assertEquals(91, queryInt(session, "SELECT available_stock FROM ticket_type WHERE id = 51"));
            session.rollback();
        }
    }

    @Test
    @DisplayName("increaseBooked：booked < capacity 且 OPEN 才成功；CLOSED 场次影响 0 行")
    void increaseBooked_isConditional() throws Exception {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertEquals(1, session.update(NS + ".increaseBooked", Map.of("sessionId", 31L)));
            assertEquals(11, queryInt(session, "SELECT booked FROM event_session WHERE id = 31"));

            // 33 号场次已满（booked == capacity）且 CLOSED
            assertEquals(0, session.update(NS + ".increaseBooked", Map.of("sessionId", 33L)),
                    "名额满或场次关闭都必须影响 0 行");
            session.rollback();
        }
    }

    @Test
    @DisplayName("decreaseBooked：booked > 0 才回补，0 时影响 0 行")
    void decreaseBooked_isConditional() throws Exception {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertEquals(1, session.update(NS + ".decreaseBooked", Map.of("sessionId", 31L)));
            assertEquals(9, queryInt(session, "SELECT booked FROM event_session WHERE id = 31"));

            execute(session, "UPDATE event_session SET booked = 0 WHERE id = 32");
            assertEquals(0, session.update(NS + ".decreaseBooked", Map.of("sessionId", 32L)),
                    "booked 已经为 0 时不能再减（ck_session_booked 也不允许负数）");
            session.rollback();
        }
    }

    // ==================================================================
    // 状态流转
    // ==================================================================

    @Test
    @DisplayName("markCheckedIn：REGISTERED → 1 行；再改一次 → 0 行；已取消/已删除 → 0 行")
    void markCheckedIn_isConditional() {
        LocalDateTime checkInTime = LocalDateTime.of(2026, 12, 20, 18, 52, 10);
        try (SqlSession session = sqlSessionFactory.openSession()) {
            Map<String, Object> first = Map.of("id", 208L, "checkInTime", checkInTime);
            assertEquals(1, session.update(NS + ".markCheckedIn", first), "第一次扫描应抢到签到权");

            // 模拟第二个检票口同时扫同一张票：状态已不是 REGISTERED，影响 0 行
            Map<String, Object> second = Map.of("id", 208L, "checkInTime", checkInTime.plusMinutes(1));
            assertEquals(0, session.update(NS + ".markCheckedIn", second), "第二次必须影响 0 行");

            assertEquals(0, session.update(NS + ".markCheckedIn",
                    Map.of("id", 212L, "checkInTime", checkInTime)), "已取消的票不能签到");
            assertEquals(0, session.update(NS + ".markCheckedIn",
                    Map.of("id", 211L, "checkInTime", checkInTime)), "逻辑删除的票不能签到");
            session.commit();

            RegistrationRow row = session.selectOne(NS + ".selectDetailById", 208L);
            assertEquals("CHECKED_IN", row.getStatus());
            assertEquals(checkInTime, row.getCheckInTime(), "首次签到时间不能被第二次覆盖");
        }
    }

    @Test
    @DisplayName("markRefunded：REGISTERED → 1 行；再退一次 / 已取消的票 → 0 行")
    void markRefunded_isConditional() {
        LocalDateTime cancelledAt = LocalDateTime.of(2026, 12, 15, 9, 30, 0);
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertEquals(1, session.update(NS + ".markRefunded",
                    Map.of("id", 209L, "cancelledAt", cancelledAt)));
            assertEquals(0, session.update(NS + ".markRefunded",
                    Map.of("id", 209L, "cancelledAt", cancelledAt)), "同一张票只能退一次");
            // 212 已经是 CANCELLED，不能再变成 REFUNDED
            assertEquals(0, session.update(NS + ".markRefunded",
                    Map.of("id", 212L, "cancelledAt", cancelledAt)));
            // 211 逻辑删除
            assertEquals(0, session.update(NS + ".markRefunded",
                    Map.of("id", 211L, "cancelledAt", cancelledAt)));
            session.commit();

            RegistrationRow row = session.selectOne(NS + ".selectDetailById", 209L);
            assertEquals("REFUNDED", row.getStatus());
            assertEquals(cancelledAt, row.getCancelledAt(), "退票时间要落库，票面据此显示失效时间");
        }
    }

    @Test
    @DisplayName("markCancelled：本人取消 1 行；重复取消 0 行；他人取消 0 行")
    void markCancelled_bySelf() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 14, 16, 0, 0);
        try (SqlSession session = sqlSessionFactory.openSession()) {
            Map<String, Object> params = new HashMap<>();
            params.put("id", 208L);
            params.put("userId", 4L);
            params.put("cancelledAt", now);

            assertEquals(1, session.update(NS + ".markCancelled", params));

            // 状态已不是 REGISTERED
            assertEquals(0, session.update(NS + ".markCancelled", params), "同一张票只能取消一次");

            // 用户 15 想取消用户 4 的票（209）：user_id 条件挡住
            Map<String, Object> others = new HashMap<>();
            others.put("id", 209L);
            others.put("userId", 15L);
            others.put("cancelledAt", now);
            assertEquals(0, session.update(NS + ".markCancelled", others), "不能取消别人的报名");

            session.commit();
            RegistrationRow row = session.selectOne(NS + ".selectDetailById", 208L);
            assertEquals("CANCELLED", row.getStatus());
            assertEquals(now, row.getCancelledAt());
        }
    }

    @Test
    @DisplayName("markCancelled：userId 传 null（ADMIN 代取消）时能取消别人的报名")
    void markCancelled_byAdmin() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 14, 16, 0, 0);
        try (SqlSession session = sqlSessionFactory.openSession()) {
            Map<String, Object> params = new HashMap<>();
            params.put("id", 209L);
            params.put("userId", null);
            params.put("cancelledAt", now);

            assertEquals(1, session.update(NS + ".markCancelled", params), "不拼 user_id 条件时应能代取消");
            session.commit();
            RegistrationRow row = session.selectOne(NS + ".selectDetailById", 209L);
            assertEquals("CANCELLED", row.getStatus());
        }
    }

    // ==================================================================
    // 活动报名名单（文档 9.4.7）
    // ==================================================================

    private Map<String, Object> eventParams(Long sessionId, String status, String keyword) {
        Map<String, Object> params = new HashMap<>();
        params.put("eventId", 21L);
        params.put("sessionId", sessionId);
        params.put("status", status);
        params.put("keyword", keyword);
        params.put("offset", 0);
        params.put("size", 10);
        return params;
    }

    @Test
    @DisplayName("名单：带出全名与学号；逻辑删除的不出现；total 与 records 一致")
    void selectEventPage_ok() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<EventRegistrationRow> rows = session.selectList(NS + ".selectEventPage",
                    eventParams(null, null, null));

            // 21 号活动下未删除的报名：208、209、210、212（211 已逻辑删除）
            assertEquals(4, rows.size());
            assertEquals(4L, session.<Long>selectOne(NS + ".countEvent", eventParams(null, null, null)));

            EventRegistrationRow first = rows.get(0);
            assertEquals(212L, first.getId(), "按 created_at 倒序，最新报名的排最前");
            assertTrue(rows.stream().anyMatch(r -> "熊步云".equals(r.getRealName())));
            assertTrue(rows.stream().anyMatch(r -> "2024720439".equals(r.getStudentNo())));
            assertTrue(rows.stream().noneMatch(r -> r.getId() == 211L), "逻辑删除的不该出现");
        }
    }

    @Test
    @DisplayName("名单：按场次筛选，31 场次只出 208/210/212")
    void selectEventPage_bySession() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<EventRegistrationRow> rows = session.selectList(NS + ".selectEventPage",
                    eventParams(31L, null, null));
            assertEquals(3, rows.size());
            assertTrue(rows.stream().allMatch(r -> r.getSessionId() == 31L));
        }
    }

    @Test
    @DisplayName("名单：按状态筛选，CANCELLED 只出 212")
    void selectEventPage_byStatus() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<EventRegistrationRow> rows = session.selectList(NS + ".selectEventPage",
                    eventParams(null, "CANCELLED", null));
            assertEquals(1, rows.size());
            assertEquals(212L, rows.get(0).getId());
        }
    }

    @Test
    @DisplayName("名单：keyword 命中姓名 / 单号 / 票码三种")
    void selectEventPage_byKeyword() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            // 姓名：用户 4 在 21 号活动下有 208、209、212 三条
            assertEquals(3, session.selectList(NS + ".selectEventPage",
                    eventParams(null, null, "熊步云")).size(), "用户 4 的 208/209/212 都该命中");
            // 单号
            List<EventRegistrationRow> byNo = session.selectList(NS + ".selectEventPage",
                    eventParams(null, null, "R20261213000210"));
            assertEquals(1, byNo.size());
            assertEquals(210L, byNo.get(0).getId());
            // 票码
            List<EventRegistrationRow> byCode = session.selectList(NS + ".selectEventPage",
                    eventParams(null, null, "EVTZZ99"));
            assertEquals(1, byCode.size());
            assertEquals(210L, byCode.get(0).getId());
            // 匹配不到
            assertEquals(0L, session.<Long>selectOne(NS + ".countEvent", eventParams(null, null, "查无此人")));
        }
    }

    @Test
    @DisplayName("selectEventOrganizerId：存在返回组织者，删除/不存在返回 null")
    void selectEventOrganizerId() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertEquals(2L, session.<Long>selectOne(NS + ".selectEventOrganizerId", 21L));
            assertNull(session.selectOne(NS + ".selectEventOrganizerId", 22L), "已删除的活动");
            assertNull(session.selectOne(NS + ".selectEventOrganizerId", 999L));
        }
    }

    // ==================================================================
    // 单票核验记录
    // ==================================================================

    @Test
    @DisplayName("selectCheckinRecords：按票码能带回失败记录（registration_id 为 NULL 的那些）")
    void selectCheckinRecords() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<CheckinRecordBriefRow> rows = session.selectList(NS + ".selectCheckinRecords", "EVT7K3M9Q2XB5N8");

            assertEquals(2, rows.size(), "成功 1 条 + 失败 1 条，才是完整的扫描轨迹");
            assertEquals("SUCCESS", rows.get(0).getResult(), "按时间倒序，成功的在后");
            assertEquals("核验成功，请入场", rows.get(0).getMessage());
            assertEquals("张三", rows.get(0).getCheckerName());
            assertEquals("EXPIRED", rows.get(1).getResult(), "失败记录 registration_id 为 NULL，按报名 id 查会漏掉它");
        }
    }

    @Test
    @DisplayName("selectCheckinRecords：没有记录返回空列表")
    void selectCheckinRecords_empty() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertTrue(session.selectList(NS + ".selectCheckinRecords", "EVTNOTEXIST00000").isEmpty());
        }
    }

    @Test
    @DisplayName("selectOrderIdByRegistration：付费票取消时带回 orderId")
    void selectOrderIdByRegistration() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertEquals(77L, session.<Long>selectOne(NS + ".selectOrderIdByRegistration", 208L));
            assertNull(session.selectOne(NS + ".selectOrderIdByRegistration", 209L));
        }
    }

    // ==================================================================
    // 当日单号计数
    // ==================================================================

    @Test
    @DisplayName("countByDayPrefix：只数当天前缀的单号，用作 6 位日内序号的基数")
    void countByDayPrefix() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            // 种子数据里 5 条报名都在 2026-12-13；其中 211 逻辑删除、212 已取消
            Long today = session.selectOne(NS + ".countByDayPrefix", "R20261213");
            assertEquals(5L, today, "单号一旦用过就是历史事实：已删除/已取消的也要算进号段");

            Long other = session.selectOne(NS + ".countByDayPrefix", "R20261214");
            assertEquals(0L, other);

            Long none = session.selectOne(NS + ".countByDayPrefix", "R20200101");
            assertEquals(0L, none);
        }
    }
}
