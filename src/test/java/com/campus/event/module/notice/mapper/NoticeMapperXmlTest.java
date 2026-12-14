package com.campus.event.module.notice.mapper;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Mapper XML 静态校验（不连数据库）。
 * <p>
 * 价值：MyBatis 的 XML 错误（namespace 拼错、&lt;include&gt; 引用了不存在的 sql 片段、
 * resultType 类名写错）在启动时才炸；这里在单测阶段就把它按住。
 */
class NoticeMapperXmlTest {

    private static final String RESOURCE = "mapper/notice/NoticeMapper.xml";
    private static final String NAMESPACE = "com.campus.event.module.notice.mapper.NoticeMapper";

    @Test
    @DisplayName("mapper XML 可解析，五个语句 id 齐全")
    void mapperXmlShouldBeParsable() throws Exception {
        Configuration configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);

        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(RESOURCE)) {
            assertNotNull(in, "找不到 " + RESOURCE + "，检查 resources/mapper 目录与 mapper-locations 配置");
            new XMLMapperBuilder(in, configuration, RESOURCE, configuration.getSqlFragments()).parse();
        }

        assertTrue(configuration.hasStatement(NAMESPACE + ".selectPageByUser"));
        assertTrue(configuration.hasStatement(NAMESPACE + ".countByUser"));
        assertTrue(configuration.hasStatement(NAMESPACE + ".countUnread"));
        assertTrue(configuration.hasStatement(NAMESPACE + ".markRead"));
        assertTrue(configuration.hasStatement(NAMESPACE + ".markAllRead"));
    }
}
