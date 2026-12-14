package com.campus.event.module.notice.mapper;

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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 用内嵌 H2（MODE=MySQL）把 Mapper XML 里的 SQL 真正跑一遍。
 * <p>
 * 为什么值得写：{@link NoticeMapperXmlTest} 只能证明 XML 语法合法，
 * 证明不了 `(user_id = ? OR user_id IS NULL)` 的括号位置、LIMIT/OFFSET 顺序、UPDATE 的 WHERE 组合是否真能跑。
 * 本机 MySQL 没启动时，这是唯一能在提交前发现 SQL 写错的手段。
 * <p>
 * 注意：这里直接按 statement id 调 SQL，不经过 Mapper 代理——
 * MyBatis-Plus 的 BaseMapper 语句是 MP 在容器启动时注入的，脱离 Spring 容器不存在。
 */
class NoticeMapperH2Test {

    private static final String RESOURCE = "mapper/notice/NoticeMapper.xml";
    private static final String NS = "com.campus.event.module.notice.mapper.NoticeMapper";

    private SqlSessionFactory sqlSessionFactory;

    @BeforeEach
    void setUp() throws Exception {
        // DB_CLOSE_DELAY=-1：连接关闭后内存库不销毁；MODE=MySQL 让 LIMIT/OFFSET 等语法贴近生产
        UnpooledDataSource dataSource = new UnpooledDataSource("org.h2.Driver",
                "jdbc:h2:mem:notice_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");

        // H2 版本的建表语句：只省略 MySQL 专有的 ENGINE / CHARSET / 列级 COMMENT，
        // 列名、类型、可空性与 sql/schema.sql 中的 notice 表保持一致
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP ALL OBJECTS");
            statement.execute("""
                    CREATE TABLE notice (
                      id BIGINT AUTO_INCREMENT PRIMARY KEY,
                      user_id BIGINT NULL,
                      event_id BIGINT NULL,
                      type VARCHAR(24) NOT NULL,
                      title VARCHAR(200) NOT NULL,
                      content VARCHAR(1000) NULL,
                      read_flag TINYINT NOT NULL DEFAULT 0,
                      created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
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

    private void insert(long id, Long userId, String type, int readFlag, String createdAt) {
        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            Connection connection = session.getConnection();
            try (var ps = connection.prepareStatement(
                    "INSERT INTO notice (id, user_id, event_id, type, title, content, read_flag, created_at) "
                            + "VALUES (?, ?, 21, ?, '标题', '正文', ?, ?)")) {
                ps.setLong(1, id);
                if (userId == null) {
                    ps.setNull(2, java.sql.Types.BIGINT);
                } else {
                    ps.setLong(2, userId);
                }
                ps.setString(3, type);
                ps.setInt(4, readFlag);
                ps.setString(5, createdAt);
                ps.executeUpdate();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static Map<String, Object> params(Long userId, String type, Integer readFlag, Integer offset, Integer size) {
        Map<String, Object> map = new HashMap<>();
        map.put("userId", userId);
        map.put("type", type);
        map.put("readFlag", readFlag);
        map.put("offset", offset);
        map.put("size", size);
        return map;
    }

    @Test
    @DisplayName("列表：点对点 + 广播可见，别人的点对点不可见，按时间倒序")
    void selectPageByUser_scopeAndOrder() {
        insert(1L, 15L, "REGISTER_SUCCESS", 0, "2026-12-13 20:40:12");
        insert(2L, null, "EVENT_CHANGED", 0, "2026-12-13 21:00:00");
        insert(3L, 99L, "REGISTER_SUCCESS", 0, "2026-12-13 22:00:00");

        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<Object> rows = session.selectList(NS + ".selectPageByUser",
                    params(15L, null, null, 0, 10));
            assertEquals(2, rows.size(), "只应看到自己的 1 条与广播 1 条");
            // 倒序：21:00 的广播排在自己的 20:40 之前
            assertEquals("EVENT_CHANGED",
                    ((com.campus.event.module.notice.entity.Notice) rows.get(0)).getType());

            long total = session.selectOne(NS + ".countByUser", params(15L, null, null, null, null));
            assertEquals(2L, total, "total 必须与 records 用同一套过滤条件");
        }
    }

    @Test
    @DisplayName("列表：分页 offset 生效，且按类型过滤")
    void selectPageByUser_pagingAndTypeFilter() {
        insert(1L, 15L, "REGISTER_SUCCESS", 0, "2026-12-13 20:00:00");
        insert(2L, 15L, "REFUND", 0, "2026-12-13 21:00:00");
        insert(3L, 15L, "REGISTER_SUCCESS", 0, "2026-12-13 22:00:00");

        try (SqlSession session = sqlSessionFactory.openSession()) {
            List<Object> firstPage = session.selectList(NS + ".selectPageByUser",
                    params(15L, "REGISTER_SUCCESS", null, 0, 1));
            assertEquals(1, firstPage.size());
            assertEquals(3L, ((com.campus.event.module.notice.entity.Notice) firstPage.get(0)).getId());

            List<Object> secondPage = session.selectList(NS + ".selectPageByUser",
                    params(15L, "REGISTER_SUCCESS", null, 1, 1));
            assertEquals(1L, ((com.campus.event.module.notice.entity.Notice) secondPage.get(0)).getId());
        }
    }

    @Test
    @DisplayName("已读：本人的改动 1 行，别人的改动 0 行（越权在 SQL 层就被挡住）")
    void markRead_ownership() {
        insert(1L, 15L, "REGISTER_SUCCESS", 0, "2026-12-13 20:00:00");
        insert(2L, null, "EVENT_CHANGED", 0, "2026-12-13 21:00:00");

        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            Map<String, Object> own = new HashMap<>();
            own.put("id", 1L);
            own.put("userId", 15L);
            assertEquals(1, session.update(NS + ".markRead", own));

            Map<String, Object> other = new HashMap<>();
            other.put("id", 1L);
            other.put("userId", 99L);
            assertEquals(0, session.update(NS + ".markRead", other), "别人的通知不能被我标记");

            Map<String, Object> broadcast = new HashMap<>();
            broadcast.put("id", 2L);
            broadcast.put("userId", 15L);
            assertEquals(1, session.update(NS + ".markRead", broadcast), "广播谁都能标记");
        }
    }

    @Test
    @DisplayName("未读数：只算未读，且含广播；全部已读后归零")
    void unreadCountAndMarkAll() {
        insert(1L, 15L, "REGISTER_SUCCESS", 0, "2026-12-13 20:00:00");
        insert(2L, 15L, "REFUND", 1, "2026-12-13 21:00:00");
        insert(3L, null, "EVENT_CHANGED", 0, "2026-12-13 22:00:00");
        insert(4L, 99L, "REGISTER_SUCCESS", 0, "2026-12-13 23:00:00");

        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            Map<String, Object> param = new HashMap<>();
            param.put("userId", 15L);
            assertEquals(2, (int) session.selectOne(NS + ".countUnread", param), "1 条自己的未读 + 1 条广播");

            assertEquals(2, session.update(NS + ".markAllRead", param));
            assertEquals(0, (int) session.selectOne(NS + ".countUnread", param));
        }
    }
}
