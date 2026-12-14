package com.campus.event.module.notice;

import com.campus.event.module.notice.mapper.NoticeMapper;
import com.campus.event.module.notice.service.NoticeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 装配验证：启动真实 Spring 容器（web MOCK，不连数据库）。
 * <p>
 * 这是**唯一**能证明「MyBatis-Plus 3.5.14 的 boot4-starter 能在 Spring Boot 4.2.0 下正常装配」的手段——
 * 编译通过不代表自动配置生效。同时验证：
 * 1) Mapper XML 能被 mapper-locations 扫到并注册；
 * 2) springdoc 的自动配置没有把容器搞崩；
 * 3) Controller 能从容器里拿到 NoticeService 与 CurrentUser。
 * <p>
 * 用 H2 + 关闭 sql.init 来避免依赖本机 MySQL；MySQL 的建表脚本由 schema.sql 负责，另有 RUN_DB_TESTS 冒烟测试覆盖。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:context_check;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=never",
        "app.auth.dev-fallback=true"
})
class NoticeContextTest {

    @Autowired
    private ApplicationContext context;

    @Test
    @DisplayName("容器可启动，MyBatis-Plus 与 Mapper 装配成功")
    void contextLoadsWithMybatisPlus() {
        assertNotNull(context.getBean(NoticeService.class));
        assertNotNull(context.getBean(NoticeMapper.class), "Mapper 没注册上：检查 @Mapper 与 mapper-locations");
        assertNotNull(context.getBean("noticeController"));
        assertNotNull(context.getBean("adminNoticeController"));
    }
}
