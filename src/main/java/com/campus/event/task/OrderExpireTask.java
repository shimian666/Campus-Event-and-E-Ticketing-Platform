package com.campus.event.task;

import com.campus.event.module.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 订单超时关单（文档 10.5 业务路径的第 5—6 步 / 10.4.5）。
 * <p>
 * 下单时占了库存与名额，用户 15 分钟不付就必须还回去，否则「占着不买」会把票锁死——
 * 这是「先扣库存」这套设计的必要配套，不是可选项。
 * <p>
 * 三个设计点：
 * <ol>
 *   <li><b>每分钟一次、批量上限 200</b>：用 fixedDelay 而不是 cron，避免上一轮没跑完就叠下一轮；</li>
 *   <li><b>异常全部吃掉只记日志</b>：一次扫表失败（比如库连接抖动）不能让调度线程死掉——
 *       Spring 的调度器在任务抛异常后会继续下一轮，但堆栈会刷屏且丢上下文，自己 catch 更清楚；</li>
 *   <li><b>可关闭</b>：{@code order.expire-task.enabled=false} 时整个 Bean 不注册，
 *       本地演示「超时前支付」时不会被后台任务抢先把单关掉。</li>
 * </ol>
 * 关单的业务逻辑在 {@link OrderService#expireOverdue()}，本类只负责触发与日志。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "order.expire-task", name = "enabled", matchIfMissing = true)
public class OrderExpireTask {

    private final OrderService orderService;

    /**
     * 首次延迟 60 秒：让应用（以及首次建表 / 数据初始化）先稳定，避免启动瞬间就打库。
     * 之后每 60 秒扫一次——与 15 分钟的支付时限相比，1 分钟的滞后对用户体验无影响，
     * 但能把「每分钟一次全表条件扫描」的代价压到最低（走 idx_order_status_expire）。
     */
    @Scheduled(initialDelayString = "${order.expire-task.initial-delay-ms:60000}",
            fixedDelayString = "${order.expire-task.interval-ms:60000}")
    public void closeExpiredOrders() {
        try {
            int closed = orderService.expireOverdue();
            if (closed > 0) {
                log.info("订单超时关单完成，本次关闭 {} 笔", closed);
            }
        } catch (Exception e) {
            // 不往外抛：抛出去只会让调度线程打一整页堆栈，下一轮照样会重试
            log.error("订单超时关单任务执行失败，将在下一轮重试", e);
        }
    }
}
