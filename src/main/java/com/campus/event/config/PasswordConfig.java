package com.campus.event.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码摘要策略：BCrypt。
 *
 * <p>sys_user.password 列长 128，BCrypt 摘要固定 60 字符（$2a$10$ 开头），
 * 留出的余量是给将来换算法（如 Argon2）时不用改表。
 *
 * <p>强度用默认 10 轮：单次校验约 60—80ms，登录接口 P95 能压在 500ms 内；
 * 调到 12 轮会让登录明显变慢，演示时反而像卡顿。
 */
@Configuration
public class PasswordConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
