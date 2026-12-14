package com.campus.event.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.campus.event.common.result.PageResult;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置。
 *
 * <p>只装分页插件。刻意不装 OptimisticLockerInnerInterceptor：本项目 event_session 的
 * version 由手写 SQL 的 {@code version = version + 1} 维护（文档 7.6），
 * 若再开启 @Version 拦截器，updateById 会二次自增，导致乐观锁版本号跳变、冲突判定失效。
 *
 * <p>Mapper 接口统一用 {@code @Mapper} 标注，由 starter 自动扫描，因此这里不写 @MapperScan
 * ——按包通配扫描会把 module 下的 Service 接口一起注册成 Mapper。
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        // 与 PageResult 的上限保持一致，防止前端传 size=100000 拖库
        pagination.setMaxLimit((long) PageResult.MAX_SIZE);
        pagination.setOverflow(false);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
