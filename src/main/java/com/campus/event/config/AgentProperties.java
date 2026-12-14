package com.campus.event.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 智能体的运行参数，对应 application.yaml 的 {@code app.agent}（文档 14.2、14.6）。
 *
 * <p>三个值都能在不改代码的前提下调：演示时把有效期改长避免卡片失效，
 * 或者把工具调用上限调小观察模型如何收敛。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.agent")
public class AgentProperties {

    /** 待确认动作的有效期（秒），过期后确认接口返回 80003 */
    private int pendingTtlSeconds = 300;

    /** 每轮对话带给模型的历史轮数上限 */
    private int maxHistoryTurns = 10;

    /** 单轮允许的工具调用次数上限，超出后工具直接返回限流错误 */
    private int maxToolCalls = 5;
}
