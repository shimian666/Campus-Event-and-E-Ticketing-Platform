package com.campus.event.module.notice.mapper;

import com.campus.event.module.notice.dto.ReminderTargetRow;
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
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 用内嵌 H2（MODE=MySQL）把开场提醒的扫描 SQL 真跑一遍。
 * <p>
 * 这条 SQL 的风险不在语法，而在<b>筛选条件的组合语义</b>，只有真跑才能证明：
 * <ul>
 *   <li>窗口边界：{@code start_time <= until} 要含右端点，{@code > now} 要排除已开场的；</li>
 *   <li>状态过滤：CANCELLED / CHECKED_IN / 逻辑删除的报名都不该被打扰；</li>
 *   <li>活动与场次的 deleted、status 生效；</li>
 *   <li><b>去重</b>：同一活动多场次时，第 1 场的提醒不能挡住第 2 场——这是
 *       {@code TIMESTAMPDIFF(HOUR, n.created_at, s.start_time) <= 24} 这个条件存在的唯一理由；</li>
 *   <li>类型不同的通知（REGISTER_SUCCESS）不参与去重。</li>
 * </ul>
 */
class ReminderScanMapperH2Test {

    private static final String RESOURCE = "mapper/notice/ReminderScanMapper.xml";
    private static final String NS = "com.campus.event.module.notice.mapper.ReminderScanMapper";

    /** 固定时钟：2026-12-14 16:00，窗口上界 = 2026-12-15 16:00 */
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 16, 0, 0);
    private static final int WINDOW_HOURS = 24;

    private SqlSessionFactory sqlSessionFactory;

    @BeforeEach
    void setUp() throws Exception {
        UnpooledDataSource dataSource = new UnpooledDataSource("org.h2.Driver",
                "jdbc:h2:mem:remind_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");

        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP ALL OBJECTS");
            statement.execute("""
                    CREATE TABLE event_info (
                      id BIGINT PRIMARY KEY,
                      title VARCHAR(200) NOT NULL,
                      status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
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
                      status VARCHAR(24) NOT NULL DEFAULT 'OPEN',
                      deleted TINYINT NOT NULL DEFAULT 0
                    )
                    """);
            statement.execute("""
                    CREATE TABLE registration (
                      id BIGINT PRIMARY KEY,
                      user_id BIGINT NOT NULL,
                      event_id BIGINT NOT NULL,
                      session_id BIGINT NOT NULL,
                      status VARCHAR(24) NOT NULL DEFAULT 'REGISTERED',
                      deleted TINYINT NOT NULL DEFAULT 0
                    )
                    """);
            statement.execute("""
                    CREATE TABLE notice (
                      id BIGINT PRIMARY KEY,
                      user_id BIGINT,
                      event_id BIGINT,
                      type VARCHAR(24) NOT NULL,
                      title VARCHAR(200) NOT NULL,
                      content VARCHAR(1000),
                      read_flag TINYINT NOT NULL DEFAULT 0,
                      created_at DATETIME
                    )
                    """);

            // ---------- 活动：正常 / 已取消 / 已删除 ----------
            statement.execute("INSERT INTO event_info (id, title, status, deleted) VALUES "
                    + "(21, '人工智能前沿讲座', 'PUBLISHED', 0),"
                    + "(22, '已取消的活动', 'CANCELLED', 0),"
                    + "(23, '已删除的活动', 'PUBLISHED', 1)");

            // ---------- 场次 ----------
            statement.execute("INSERT INTO event_session (id, event_id, title, start_time, end_time, status, deleted) VALUES "
                    // 31：+27h，窗口外
                    + "(31, 21, '第一场 19:00', TIMESTAMP '2026-12-15 19:00:00', TIMESTAMP '2026-12-15 21:00:00', 'OPEN', 0),"
                    // 32：+16h，窗口内
                    + "(32, 21, '第二场 08:00', TIMESTAMP '2026-12-15 08:00:00', TIMESTAMP '2026-12-15 10:00:00', 'OPEN', 0),"
                    // 33：已开场
                    + "(33, 21, '已开场', TIMESTAMP '2026-12-14 15:00:00', TIMESTAMP '2026-12-14 17:00:00', 'OPEN', 0),"
                    // 34：活动已取消
                    + "(34, 22, '取消活动的场次', TIMESTAMP '2026-12-15 02:00:00', TIMESTAMP '2026-12-15 04:00:00', 'OPEN', 0),"
                    // 35：正好 24 小时后，右端点边界
                    + "(35, 21, '第三场 16:00', TIMESTAMP '2026-12-15 16:00:00', TIMESTAMP '2026-12-15 18:00:00', 'OPEN', 0),"
                    // 36：场次已逻辑删除
                    + "(36, 21, '已删除场次', TIMESTAMP '2026-12-15 10:00:00', TIMESTAMP '2026-12-15 12:00:00', 'OPEN', 1),"
                    // 37：停止报名但未开场——已报名的人仍该被提醒
                    + "(37, 21, '已关闭报名', TIMESTAMP '2026-12-15 12:00:00', TIMESTAMP '2026-12-15 14:00:00', 'CLOSED', 0),"
                    // 38：活动已逻辑删除
                    + "(38, 23, '删除活动的场次', TIMESTAMP '2026-12-15 09:00:00', TIMESTAMP '2026-12-15 11:00:00', 'OPEN', 0)");

            // ---------- 报名 ----------
            statement.execute("INSERT INTO registration (id, user_id, event_id, session_id, status, deleted) VALUES "
                    + "(208, 4, 21, 32, 'REGISTERED', 0),"     // ✓ 窗口内
                    + "(209, 15, 21, 32, 'CANCELLED', 0),"     // ✗ 已取消
                    + "(210, 16, 21, 32, 'CHECKED_IN', 0),"    // ✗ 已签到
                    + "(211, 17, 21, 32, 'REGISTERED', 1),"    // ✗ 逻辑删除
                    + "(212, 18, 21, 31, 'REGISTERED', 0),"    // ✗ 窗口外
                    + "(213, 19, 21, 33, 'REGISTERED', 0),"    // ✗ 已开场
                    + "(214, 20, 22, 34, 'REGISTERED', 0),"    // ✗ 活动取消
                    + "(215, 21, 21, 35, 'REGISTERED', 0),"    // ✓ 右端点
                    + "(216, 22, 21, 32, 'REGISTERED', 0),"    // ✗ 已提醒（10:00，窗口起点 08:00 之后）
                    + "(218, 24, 21, 35, 'REGISTERED', 0),"    // ✓ 第 2 场：旧提醒早于本场窗口起点
                    + "(219, 24, 21, 32, 'REGISTERED', 0),"    // ✗ 第 1 场：09:00 已提醒
                    + "(220, 25, 21, 37, 'REGISTERED', 0),"    // ✓ CLOSED 场次也要提醒
                    + "(221, 26, 23, 38, 'REGISTERED', 0)");   // ✗ 活动已删除

            // ---------- 已存在的通知 ----------
            statement.execute("INSERT INTO notice (id, user_id, event_id, type, title, created_at) VALUES "
                    // 216 的提醒：12-15 08:00 开场，窗口起点 12-14 08:00，10:00 在窗口内 → 已提醒
                    + "(901, 22, 21, 'EVENT_REMINDER', '提醒', TIMESTAMP '2026-12-14 10:00:00'),"
                    // 用户 24 收到的提醒：落在第 1 场（08:00）窗口内，但早于第 2 场（16:00）窗口起点
                    + "(902, 24, 21, 'EVENT_REMINDER', '提醒', TIMESTAMP '2026-12-14 09:00:00'),"
                    // 类型不同：不能挡住 208 的提醒
                    + "(903, 4, 21, 'REGISTER_SUCCESS', '报名成功', TIMESTAMP '2026-12-14 12:00:00')");
        }

        Environment environment = new Environment("h2-remind", new JdbcTransactionFactory(), dataSource);
        Configuration configuration = new Configuration(environment);
        configuration.setMapUnderscoreToCamelCase(true);

        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(RESOURCE)) {
            assertNotNull(in, "找不到 " + RESOURCE);
            new XMLMapperBuilder(in, configuration, RESOURCE, configuration.getSqlFragments()).parse();
        }
        sqlSessionFactory = new SqlSessionFactoryBuilder().build(configuration);
    }

    @Test
    @DisplayName("扫描：窗口内、REGISTERED、活动与场次有效、未提醒过的报名，按开场时间升序")
    void selectPendingReminders_filtersAndOrders() {
        List<ReminderTargetRow> rows = query(NOW.plusHours(WINDOW_HOURS), 200);

        // 期望：208（08:00）、220（12:00）、215 与 218（16:00，同场次按 id 升序）
        assertEquals(4, rows.size(), "实际命中：" + rows.stream().map(ReminderTargetRow::getRegistrationId).toList());
        assertEquals(List.of(208L, 220L, 215L, 218L),
                rows.stream().map(ReminderTargetRow::getRegistrationId).toList());
    }

    @Test
    @DisplayName("扫描：带出活动名、场次名与开场时间，供拼文案用")
    void selectPendingReminders_carriesTitles() {
        ReminderTargetRow row = query(NOW.plusHours(WINDOW_HOURS), 200).get(0);

        assertEquals(4L, row.getUserId());
        assertEquals(21L, row.getEventId());
        assertEquals("人工智能前沿讲座", row.getEventTitle());
        assertEquals("第二场 08:00", row.getSessionTitle());
        assertEquals(LocalDateTime.of(2026, 12, 15, 8, 0, 0), row.getStartTime());
    }

    @Test
    @DisplayName("扫描：右端点包含、左端点排除（正好 24 小时后要提醒，已开场的不提醒）")
    void selectPendingReminders_windowBoundary() {
        // 上界收窄到 23 小时（12-15 15:00）：16:00 开场的 35 落在窗口外
        List<Long> in23h = query(NOW.plusHours(23), 200).stream()
                .map(ReminderTargetRow::getRegistrationId).toList();
        assertEquals(List.of(208L, 220L), in23h);

        // 上界放到 24 小时（12-15 16:00）：35 正好压线，必须进来（<= until 是闭区间）
        List<Long> in24h = query(NOW.plusHours(WINDOW_HOURS), 200).stream()
                .map(ReminderTargetRow::getRegistrationId).toList();
        assertEquals(List.of(208L, 220L, 215L, 218L), in24h, "正好 24 小时后开场必须算在窗口内");

        // 上界 == now：区间退化为空（start_time > now 与 <= now 无交集）
        assertEquals(List.of(), query(NOW, 200).stream()
                .map(ReminderTargetRow::getRegistrationId).toList());
    }

    @Test
    @DisplayName("扫描：去重按场次窗口判定——第 1 场的提醒不挡住第 2 场")
    void selectPendingReminders_dedupPerSession() {
        List<ReminderTargetRow> rows = query(NOW.plusHours(WINDOW_HOURS), 200);

        // 用户 24 报了两场：08:00 那场已提醒（219 不出现），16:00 那场要提醒（218 出现）
        List<Long> user24 = rows.stream()
                .filter(r -> r.getUserId() == 24L)
                .map(ReminderTargetRow::getRegistrationId)
                .toList();
        assertEquals(List.of(218L), user24);
    }

    @Test
    @DisplayName("扫描：limit 生效，防止一次捞太多")
    void selectPendingReminders_respectsLimit() {
        assertEquals(2, query(NOW.plusHours(WINDOW_HOURS), 2).size());
    }

    private List<ReminderTargetRow> query(LocalDateTime until, int limit) {
        Map<String, Object> params = new HashMap<>();
        params.put("now", NOW);
        params.put("until", until);
        params.put("windowHours", WINDOW_HOURS);
        params.put("limit", limit);
        try (SqlSession session = sqlSessionFactory.openSession()) {
            return session.selectList(NS + ".selectPendingReminders", params);
        }
    }
}
