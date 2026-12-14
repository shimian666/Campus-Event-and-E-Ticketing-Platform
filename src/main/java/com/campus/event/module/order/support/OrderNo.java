package com.campus.event.module.order.support;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 订单号与支付流水号生成（文档 10.6）。
 * <p>
 * <ul>
 *   <li>{@code order_no}：O + yyyyMMddHHmm + 4 位序号，如 O20261213220077；</li>
 *   <li>{@code payment_no}：P + yyyyMMddHHmmss + 3 位序号，如 P20261213205231001。</li>
 * </ul>
 * 两条格式都「按时间可排序、可读、不暴露自增 id」——对账时人工比对单号比比对 id 快得多，
 * 而把自增 id 印在单号里等于把平台单量公开给用户。
 * <p>
 * 序号用随机数而不是「当日计数 + 1」：订单号是高频写入，计数要锁表或用 Redis INCR，
 * 本项目没有 Redis，随机 4 位（10000 种）+ 分钟前缀，撞号概率极低；真撞了由
 * {@code uk_order_no} 拒绝，Service 换号重试（与报名单号同一套策略）。
 * 支付流水号的序号只有 3 位，但同一秒内同一订单最多重试几次，同样靠 uk_pay_no 兜底。
 */
public final class OrderNo {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyyMMddHHmm");
    private static final DateTimeFormatter SECOND = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final SecureRandom RANDOM = new SecureRandom();

    private OrderNo() {
    }

    /** 订单号：O + 12 位分钟 + 4 位随机序号 */
    public static String orderNo(LocalDateTime now) {
        return "O" + MINUTE.format(now) + String.format("%04d", RANDOM.nextInt(10_000));
    }

    /** 支付流水号：P + 14 位秒 + 3 位随机序号 */
    public static String paymentNo(LocalDateTime now) {
        return "P" + SECOND.format(now) + String.format("%03d", RANDOM.nextInt(1_000));
    }
}
