package com.campus.event.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 定时任务开关（文档 2.5 task 包）。
 * <p>
 * 单独一个配置类而不是把 {@code @EnableScheduling} 挂在启动类上：定时任务是需要显式开启的
 * 能力，写在启动类里等于「所有环境默认跑」，将来加「只在生产跑」的条件就没地方挂了。
 * <p>
 * 目前只有一个任务 {@code OrderExpireTask}（订单超时关单），用
 * {@code order.expire-task.enabled=false} 可整体关闭（联调、单测时用）。
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
