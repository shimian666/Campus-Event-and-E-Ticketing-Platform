package com.campus.event.config;

import com.campus.event.security.TokenInterceptor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * MVC 拦截器与静态资源映射。
 *
 * <p>只拦 {@code /**}，公开路径由 {@link TokenInterceptor} 内部判定，
 * 不在这里用 excludePathPatterns——因为「活动列表匿名可读、创建活动必须登录」
 * 是同一个路径前缀下靠 HTTP 方法区分的，excludePathPatterns 表达不了这一点。
 */
@Configuration
@EnableConfigurationProperties({UploadProperties.class, CheckinProperties.class, AgentProperties.class})
public class WebMvcConfig implements WebMvcConfigurer {

    private final TokenInterceptor tokenInterceptor;
    private final UploadProperties uploadProperties;

    public WebMvcConfig(TokenInterceptor tokenInterceptor, UploadProperties uploadProperties) {
        this.tokenInterceptor = tokenInterceptor;
        this.uploadProperties = uploadProperties;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(tokenInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/static/**", "/favicon.ico", "/v3/api-docs/**", "/swagger-ui/**");
    }

    /**
     * 把上传目录映射到对外前缀，落地文档 3.8 的「数据库只存 URL，文件走 /static/** 访问」。
     *
     * <p>用绝对路径的 URI 做资源位置而不是拼接字符串：Windows 上盘符与反斜杠
     * 直接拼进 Spring 的 {@code file:} 位置会失效。目录尚不存在时 {@code toUri()} 末尾不带斜杠，
     * 而 Spring 要求资源位置以斜杠结尾，因此这里补一次。
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path root = Paths.get(uploadProperties.getDir()).toAbsolutePath().normalize();
        String location = root.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler(uploadProperties.getUrlPrefix() + "/**")
                .addResourceLocations(location)
                .setCachePeriod(3600);
    }
}
