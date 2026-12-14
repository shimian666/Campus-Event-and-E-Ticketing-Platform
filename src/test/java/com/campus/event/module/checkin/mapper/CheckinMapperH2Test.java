package com.campus.event.module.checkin.mapper;

import com.campus.event.module.checkin.dto.CheckinExportRow;
import com.campus.event.module.checkin.dto.CheckinRecordRow;
import com.campus.event.module.checkin.dto.CheckinTicketRow;
import com.campus.event.module.checkin.dto.EventStatRow;
import com.campus.event.module.checkin.dto.SessionStatRow;
import com.campus.event.module.checkin.dto.TicketTypeStatRow;
import com.campus.event.module.checkin.entity.CheckInRecord;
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
import java.sql.Connection;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 用内嵌 H2（MODE=MySQL）把 M8 的真实 SQL 跑一遍。
 * <p>
 * 这些是「XML 语法正确」证明不了的东西：
 * <ul>
 *   <li>失败记录 registration_id 为 NULL 时能否**重复插入**（唯一索引允许多个 NULL 才成立）；</li>
 *   <li>第二次成功记录会不会被 uk_checkin_registration 拦住（「一人只能签到一次」的数据库实现）；</li>
 *   <li>核验记录列表用 LEFT JOIN 是否还能带出失败记录（用 INNER JOIN 会让失败记录整体消失）；</li>
 *   <li>SUM(CASE WHEN ...) 的聚合口径：报名数含 CHECKED_IN、不含 CANCELLED；LEFT JOIN 下 0 报名也要出一行。</li>
 * </ul>
 * 建表语句只保留 SQL 用到的列，列名与 sql/schema.sql 完全一致。
 */
class CheckinMapperH2Test {

    private static final String RESOURCE = "mapper/checkin/CheckinMapper.xml";
    private static final String NS = "com.campus.event.module.checkin.mapper.CheckinMapper";

    private SqlSessionFactory sqlSessionFactory;

    @BeforeEach
    void setUp() throws Exception {
        UnpooledDataSource dataSource = new UnpooledDataSource("org.h2.Driver",
                "jdbc:h2:mem:checkin_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");

        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP ALL OBJECTS");
            statement.execute("""
                    CREATE TABLE event_info (
                      id BIGINT PRIMARY KEY,
                      title VARCHAR(200) NOT NULL,
                      organizer_id BIGINT NOT NULL,
                      deleted TINYINT NOT NULL DEFAULT 0
                    )
                    """);
            statement.execute("""
                    CREATE TABLE event_session (
                      id BIGINT PRIMARY KEY,
                      event_id BIGINT NOT NULL,
                      title VARCHAR(128) NOT NULL,
                      start_time DATETIME NOT NULL,
                      end_time DATETIME NOT NULL,
                      capacity INT NOT NULL DEFAULT 0,
                      booked INT NOT NULL DEFAULT 0,
                      deleted TINYINT NOT NULL DEFAULT 0
                    )
                    """);
            statement.execute("""
                    CREATE TABLE ticket_type (
                      id BIGINT PRIMARY KEY,
                      event_id BIGINT NOT NULL,
                      session_id BIGINT NOT NULL,
                      name VARCHAR(64) NOT NULL,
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
                      amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                      status VARCHAR(24) NOT NULL DEFAULT 'REGISTERED',
                      check_in_time DATETIME,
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
            // 唯一键是本模块的最后一道防线，必须照抄：registration_id 可空且唯一
            statement.execute("""
                    CREATE TABLE check_in_record (
                      id BIGINT AUTO_INCREMENT PRIMARY KEY,
                      ticket_code VARCHAR(64) NOT NULL,
                      registration_id BIGINT DEFAULT NULL,
                      session_id BIGINT DEFAULT NULL,
                      checker_id BIGINT NOT NULL,
                      result VARCHAR(24) NOT NULL,
                      message VARCHAR(255),
                      device_info VARCHAR(128),
                      created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                      CONSTRAINT uk_checkin_registration UNIQUE (registration_id)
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

            // ---------- 数据：活动 21（组织者 2，两个场次）、活动 22（组织者 99） ----------
            statement.execute("INSERT INTO sys_user (id, real_name, student_no) VALUES "
                    + "(4, '熊步云', '2024720439'), (2, '王组织', 'T001'), (15, '李同学', '2024720001'),"
                    + "(99, '别组织', 'T099'), (7, '张核验', 'T007')");
            statement.execute("INSERT INTO event_info (id, title, organizer_id) VALUES "
                    + "(21, '人工智能前沿讲座', 2), (22, '别人的活动', 99)");
            statement.execute("INSERT INTO event_session (id, event_id, title, start_time, end_time, capacity, booked) VALUES "
                    + "(31, 21, '第一场 19:00', TIMESTAMP '2026-12-20 19:00:00', TIMESTAMP '2026-12-20 21:00:00', 200, 120),"
                    + "(32, 21, '第二场 14:00', TIMESTAMP '2026-12-21 14:00:00', TIMESTAMP '2026-12-21 16:00:00', 100, 30),"
                    + "(33, 22, '别场', TIMESTAMP '2026-12-22 19:00:00', TIMESTAMP '2026-12-22 21:00:00', 50, 5)");
            statement.execute("INSERT INTO ticket_type (id, event_id, session_id, name) VALUES "
                    + "(51, 21, 31, '普通票'), (52, 21, 31, 'VIP 票'), (53, 22, 33, '别票')");
            statement.execute("INSERT INTO registration "
                    + "(id, registration_no, ticket_code, user_id, event_id, session_id, ticket_id, amount, status, check_in_time) VALUES "
                    // 208：本场次，已报名
                    + "(208, 'R00208', 'EVT208', 4, 21, 31, 51, 0.00, 'REGISTERED', NULL),"
                    // 209：已签到
                    + "(209, 'R00209', 'EVT209', 15, 21, 31, 52, 68.00, 'CHECKED_IN', TIMESTAMP '2026-12-20 18:52:10'),"
                    // 210：已取消（不计入报名数，导出仍要出现）
                    + "(210, 'R00210', 'EVT210', 4, 21, 32, 51, 0.00, 'CANCELLED', NULL),"
                    // 211：别的活动，任何按 eventId 的查询都不该带出来
                    + "(211, 'R00211', 'EVT211', 4, 22, 33, 53, 0.00, 'REFUNDED', NULL)");
            statement.execute("INSERT INTO check_in_record (ticket_code, registration_id, session_id, checker_id, result, message) VALUES "
                    + "('EVT209', 209, 31, 7, 'SUCCESS', '核验成功'),"
                    + "('EVT209', NULL, 31, 7, 'DUPLICATE', '该票已于 18:52 核验入场'),"
                    + "('BOGUS', NULL, 31, 7, 'INVALID', '票码无效，请核对')");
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

    // ============================ 扫码取数 ============================

    @Test
    @DisplayName("按票码取数：一次带出组织者、场次时间、持票人、票种（判定五步全靠它）")
    void selectByTicketCode() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            CheckinTicketRow row = session.selectOne(NS + ".selectByTicketCode", "EVT208");

            assertNotNull(row);
            assertEquals(208L, row.getRegistrationId());
            assertEquals("R00208", row.getRegistrationNo());
            assertEquals("REGISTERED", row.getStatus());
            assertEquals(2L, row.getOrganizerId(), "ORGANIZER 权限判定依赖它");
            assertEquals(31L, row.getSessionId());
            assertEquals("第一场 19:00", row.getSessionTitle());
            assertEquals("普通票", row.getTicketTypeName());
            assertEquals("熊步云", row.getHolderName());
            assertNotNull(row.getStartTime());
            assertNotNull(row.getEndTime());
        }
    }

    @Test
    @DisplayName("按票码取数：不存在的码返回 null（Service 转 70001）")
    void selectByTicketCode_notFound() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertNull(session.selectOne(NS + ".selectByTicketCode", "BOGUS"));
        }
    }

    @Test
    @DisplayName("首扫时间：只看 SUCCESS 记录，重复/无效记录不参与")
    void selectFirstSuccessTime() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            assertNotNull(session.selectOne(NS + ".selectFirstSuccessTime", 209L));
            assertNull(session.selectOne(NS + ".selectFirstSuccessTime", 208L), "208 还没签到");
        }
    }

    // ============================ 写入与唯一键 ============================

    @Test
    @DisplayName("失败记录可以重复写：registration_id 为 NULL 时唯一索引不拦（这条是「扫几次记几次」的前提）")
    void insertFailedRecords_multipleNullsAllowed() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            insert(session, "BOGUS", null, "INVALID");
            insert(session, "BOGUS", null, "INVALID");
            session.commit();

            // 种子数据里已有 1 条 BOGUS，再加 2 条 = 3 条
            long invalid = session.selectOne(NS + ".countRecords", params(21L, null, "INVALID", null));
            assertEquals(3L, invalid, "原有 1 条 + 新增 2 条，同一个码扫三次要留三条");
        }
    }

    @Test
    @DisplayName("同一报名第二条 SUCCESS 记录被 uk_checkin_registration 拒绝（一人只能签到一次的数据库实现）")
    void insertSecondSuccess_rejected() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            insert(session, "EVT208", 208L, "SUCCESS");
            session.commit();

            assertThrows(PersistenceException.class, () -> {
                insert(session, "EVT208", 208L, "SUCCESS");
                session.commit();
            }, "唯一键必须拦住第二次成功记录");
        }
    }

    // ============================ 记录列表 ============================

    @Test
    @DisplayName("记录列表：LEFT JOIN 能带出失败记录（registration_id 为 NULL 也要出现）")
    void selectRecordPage_keepsFailedRecords() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<CheckinRecordRow> rows = session.selectList(NS + ".selectRecordPage",
                    params(21L, null, null, null));

            assertEquals(3, rows.size(), "1 条成功 + 1 条重复 + 1 条无效");
            CheckinRecordRow failed = rows.stream()
                    .filter(r -> "INVALID".equals(r.getResult())).findFirst().orElseThrow();
            assertNull(failed.getRegistrationId());
            assertNull(failed.getHolderName(), "失败记录没有持票人");
            assertEquals("第一场 19:00", failed.getSessionTitle(), "靠 session_id 仍能定位检票口");

            CheckinRecordRow success = rows.stream()
                    .filter(r -> "SUCCESS".equals(r.getResult())).findFirst().orElseThrow();
            assertEquals("李同学", success.getHolderName(), "209 属于用户 15");
            assertEquals("张核验", success.getCheckerName());
        }
    }

    @Test
    @DisplayName("记录列表：ORGANIZER 范围在 SQL 里强制收窄，看不到别人活动的记录")
    void selectRecordPage_organizerScope() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            long visible = session.selectOne(NS + ".countRecords", params(21L, null, null, null));
            long othersOnly = session.selectOne(NS + ".countRecords", params(null, null, null, 99L));
            assertEquals(3L, visible);
            assertEquals(0L, othersOnly, "组织者 99 对活动 21 一条都看不到");
        }
    }

    @Test
    @DisplayName("记录列表：按结果过滤 + 分页，total 与 records 用同一套条件")
    void selectRecordPage_filterAndPage() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            Map<String, Object> p = params(21L, null, "DUPLICATE", null);
            long duplicated = session.selectOne(NS + ".countRecords", p);
            assertEquals(1L, duplicated);
            assertEquals(1, session.selectList(NS + ".selectRecordPage", p).size());

            Map<String, Object> page = params(21L, null, null, null);
            page.put("size", 2);
            page.put("offset", 2);
            assertEquals(1, session.selectList(NS + ".selectRecordPage", page).size(), "最后一页只剩 1 条");
        }
    }

    // ============================ 统计 ============================

    @Test
    @DisplayName("活动统计：报名数含 CHECKED_IN、不含 CANCELLED；退票单独计数")
    void selectEventStat() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            EventStatRow stat = session.selectOne(NS + ".selectEventStat", 21L);

            assertNotNull(stat);
            assertEquals("人工智能前沿讲座", stat.getTitle());
            assertEquals(2L, stat.getOrganizerId());
            // 208(REGISTERED) + 209(CHECKED_IN) = 2；210 已取消、211 属于别的活动
            assertEquals(2L, stat.getRegistrationCount());
            assertEquals(1L, stat.getCheckInCount());
            assertEquals(1L, stat.getCancelledCount());
            assertEquals(0L, stat.getRefundedCount());
        }
    }

    @Test
    @DisplayName("活动统计：只有退票记录的活动，报名数为 0、退票数 1（不能把 REFUNDED 算进报名）")
    void selectEventStat_emptyEvent() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            EventStatRow stat = session.selectOne(NS + ".selectEventStat", 22L);
            assertNotNull(stat);
            assertEquals(0L, stat.getRegistrationCount(), "211 是 REFUNDED，不算报名");
            assertEquals(0L, stat.getCheckInCount());
            assertEquals(1L, stat.getRefundedCount());
        }
    }

    @Test
    @DisplayName("场次统计：booked 是占位计数，与有效报名数口径不同，必须分别给出")
    void selectSessionStats() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<SessionStatRow> rows = session.selectList(NS + ".selectSessionStats", 21L);

            assertEquals(2, rows.size(), "活动 21 有两个场次");
            SessionStatRow first = rows.get(0);
            assertEquals(31L, first.getSessionId());
            assertEquals(200, first.getCapacity());
            assertEquals(120, first.getBooked());
            assertEquals(2L, first.getRegistrationCount());
            assertEquals(1L, first.getCheckInCount());

            SessionStatRow second = rows.get(1);
            assertEquals(32L, second.getSessionId());
            assertEquals(0L, second.getRegistrationCount(), "唯一的报名 210 已取消");
        }
    }

    @Test
    @DisplayName("票种统计：按 ticket_id 聚合，只算有效报名")
    void selectTicketTypeStats() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<TicketTypeStatRow> rows = session.selectList(NS + ".selectTicketTypeStats", 21L);

            assertEquals(2, rows.size());
            assertEquals(51L, rows.get(0).getTicketTypeId());
            assertEquals(1L, rows.get(0).getRegistrationCount(), "208");
            assertEquals(0L, rows.get(0).getCheckInCount());

            assertEquals(52L, rows.get(1).getTicketTypeId());
            assertEquals(1L, rows.get(1).getRegistrationCount(), "209");
            assertEquals(1L, rows.get(1).getCheckInCount());
        }
    }

    // ============================ 导出 ============================

    @Test
    @DisplayName("导出：全量含已取消，按场次开始时间 + id 排序")
    void selectExportRows() {
        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<CheckinExportRow> rows = session.selectList(NS + ".selectExportRows", 21L);

            assertEquals(3, rows.size(), "208 + 209 + 210（已取消也要在名单里）");
            assertEquals("R00208", rows.get(0).getRegistrationNo());
            assertEquals("R00210", rows.get(2).getRegistrationNo(), "场次 32 排在后面");
            CheckinExportRow cancelled = rows.get(2);
            assertEquals("CANCELLED", cancelled.getStatus());
            assertNull(cancelled.getCheckInTime());
            assertEquals("熊步云", cancelled.getRealName());
            assertEquals("2024720439", cancelled.getStudentNo());
        }
    }

    // ============================ 工具 ============================

    private void insert(SqlSession session, String ticketCode, Long registrationId, String result) {
        CheckInRecord record = new CheckInRecord();
        record.setTicketCode(ticketCode);
        record.setRegistrationId(registrationId);
        record.setSessionId(31L);
        record.setCheckerId(7L);
        record.setResult(result);
        record.setMessage(result);
        session.insert(NS + ".insertRecord", record);
    }

    private Map<String, Object> params(Long eventId, Long sessionId, String result, Long organizerId) {
        Map<String, Object> params = new HashMap<>();
        params.put("eventId", eventId);
        params.put("sessionId", sessionId);
        params.put("result", result);
        params.put("organizerId", organizerId);
        params.put("offset", 0);
        params.put("size", 10);
        return params;
    }
}
