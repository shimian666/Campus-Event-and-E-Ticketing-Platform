package com.campus.event;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 空上下文冒烟测试。
 * <p>
 * 它需要真实 MySQL（spring.sql.init 会执行 sql/schema.sql），因此默认不跑：
 * 本机没起库时整包 mvn test 会被它拖红，而它并不验证任何业务逻辑。
 * <p>
 * 需要跑：先启动 MySQL 服务，再 RUN_DB_TESTS=true ./mvnw test
 * （库由 JDBC 参数 createDatabaseIfNotExist=true 自动创建，无需手工建库）
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "RUN_DB_TESTS", matches = "true",
        disabledReason = "需要真实 MySQL；用 RUN_DB_TESTS=true 显式开启")
class EventApplicationTests {

    @Test
    void contextLoads() {
    }

}
