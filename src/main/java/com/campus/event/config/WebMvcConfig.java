package com.campus.event.config;

import com.campus.event.security.TokenInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * MVC 拦截器注册。
 *
 * <p>只拦 {@code /**}，公开路径由 {@link TokenInterceptor} 内部判定，
 * 不在这里用 excludePathPatterns——因为「活动列表匿名可读、创建活动必须登录」
 * 是同一个路径前缀下靠 HTTP 方法区分的，excludePathPatterns 表达不了这一点。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final TokenInterceptor tokenInterceptor;

    public WebMvcConfig(TokenInterceptor tokenInterceptor) {
        this.tokenInterceptor = tokenInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(tokenInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/static/**", "/favicon.ico", "/v3/api-docs/**", "/swagger-ui/**");
    }
}
