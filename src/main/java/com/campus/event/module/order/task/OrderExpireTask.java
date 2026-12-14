package com.campus.event.module.order.task;

import com.campus.event.module.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 超时关单任务（文档 18.1、18.2 的 OrderExpireTask）。
 *
 * <p>每 1 分钟扫一批 PENDING 且 expire_time 已过的订单，逐单独立事务关单：
 * 置 EXPIRED → 回补名额与库存 → 写通知。任务本身不做任何业务判断，
 * 全部交给 {@link OrderService#expireOverdue()}，这样手工触发与定时触发走同一条路径。
 *
 * <p>默认单实例执行；多实例部署需加分布式锁或改用调度中心，本项目不要求。
 */
@Component
public class OrderExpireTask {

    private static final Logger log = LoggerFactory.getLogger(OrderExpireTask.class);

    private final OrderService orderService;

    public OrderExpireTask(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(cron = "0 */1 * * * ?")
    public void closeExpiredOrders() {
        long start = System.currentTimeMillis();
        int closed = orderService.expireOverdue();
        log.info("超时关单完成，关闭 {} 单，耗时 {} ms", closed, System.currentTimeMillis() - start);
    }
}
