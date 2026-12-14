package com.campus.event.common.util;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.LongSupplier;

/**
 * 票码与对外单号生成，落地需求文档 9.4（票码）与 10.6（订单号、流水号）。
 *
 * <p>四种编号的格式：
 * <ul>
 *   <li>ticket_code —— {@code EVT} + 12 位 Base32，如 {@code EVT7K3M9Q2XB5N8}，二维码内容就是它；</li>
 *   <li>registration_no —— {@code R} + yyyyMMdd + 6 位日内序号，如 {@code R20261213000208}；</li>
 *   <li>order_no —— {@code O} + yyyyMMddHHmm + 4 位分钟序号，如 {@code O20261213220077}；</li>
 *   <li>payment_no —— {@code P} + yyyyMMddHHmmss + 3 位秒内序号，如 {@code P20261213205231001}。</li>
 * </ul>
 *
 * <p>三条设计约束：
 * <ul>
 *   <li>票码用 {@link SecureRandom} 生成，字母表去掉 {@code 0 O 1 I}——这几个字符在扫码枪、
 *       小票打印和人工口报时最容易混，去掉之后不需要额外校验位也能口头报单；</li>
 *   <li>单号里绝不出现自增 id。自增 id 拼进票码等于把报名量、报名顺序暴露给持票人
 *       （文档 19.1 S6：二维码不得泄露个人信息）；</li>
 *   <li>序号是「时间单位 + 该单位内的自增值」，不是全局自增。时间单位变了序号归零，
 *       这样单号既能按时间排序对账，也不会无限增长变长。</li>
 * </ul>
 *
 * <p>关于重启与并发：序号全在进程内存里，单实例够用；首次进入某个时间单位时调用
 * {@code seed} 取一次库里已有条数，重启后不会从 1 重新撞当日的旧号。种子查询必须由调用方
 * 以 lambda 传入，而不是写在这里——common 层不允许出现任何业务表字段（文档 2.4.4）。
 * 多实例部署时这层内存计数会重号，需换成 Redis INCR；插入撞唯一键时按文档 9.4 的
 * 做法重新取号重试，唯一索引才是真正的兜底。
 */
@Component
public class TicketCodeGenerator {

    /** 票码前缀，前缀之后的 12 位是随机段 */
    private static final String TICKET_PREFIX = "EVT";

    /** 12 位随机段；总长 15，落在 registration.ticket_code VARCHAR(64) 内 */
    private static final int TICKET_RANDOM_LENGTH = 12;

    /**
     * 32 个字符的字母表：0-9 去掉 0、1，A-Z 去掉 I、O。
     * 长度必须恰好 32，否则 {@link SecureRandom#nextInt(int)} 的取值分布会依赖取模，产生偏斜。
     */
    private static final char[] BASE32 = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyyMMddHHmm");
    private static final DateTimeFormatter SECOND = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 6 位日内序号上限，由 registration_no 的格式决定 */
    private static final long REGISTRATION_MAX = 999_999L;
    /** 4 位分钟序号上限，由 order_no 的格式决定 */
    private static final long ORDER_MAX = 9_999L;
    /** 3 位秒内序号上限，由 payment_no 的格式决定 */
    private static final long PAYMENT_MAX = 999L;

    private final SecureRandom random = new SecureRandom();

    /** 每个号段一个计数器，互不干扰；三张表的写入频率差得很远，不能共用一个序列 */
    private final Counter registrationCounter = new Counter();
    private final Counter orderCounter = new Counter();
    private final Counter paymentCounter = new Counter();

    /**
     * 生成票码，如 {@code EVT7K3M9Q2XB5N8}。撞击唯一键 uk_reg_ticket_code 时由调用方重新生成，
     * 32^12 的空间下重试一两次已是极端情况。
     */
    public String ticketCode() {
        char[] body = new char[TICKET_RANDOM_LENGTH];
        for (int i = 0; i < body.length; i++) {
            body[i] = BASE32[random.nextInt(BASE32.length)];
        }
        return TICKET_PREFIX + new String(body);
    }

    /**
     * 生成报名单号，如 {@code R20261213000208}。
     *
     * @param todayCount 当日已存在的报名条数，只在该日第一次取号时调用一次；
     *                   传 {@code () -> 0} 表示不查库、从 1 开始
     */
    public String registrationNo(LongSupplier todayCount) {
        LocalDate today = LocalDate.now();
        String unit = DAY.format(today);
        long seq = registrationCounter.next(unit, todayCount, REGISTRATION_MAX);
        return "R" + unit + digits(seq, 6);
    }

    /**
     * 生成订单号，如 {@code O20261213220077}。
     *
     * @param minuteCount 当前分钟内已存在的订单条数，只在该分钟第一次取号时调用一次
     */
    public String orderNo(LongSupplier minuteCount) {
        LocalDateTime now = LocalDateTime.now();
        String unit = MINUTE.format(now);
        long seq = orderCounter.next(unit, minuteCount, ORDER_MAX);
        return "O" + unit + digits(seq, 4);
    }

    /**
     * 生成支付流水号，如 {@code P20261213205231001}。同一订单可有多个流水（失败重试），
     * 成功流水只允许一条，由 payment_record 的 uk_pay_active_order 保证。
     *
     * @param secondCount 当前秒内已存在的流水条数，只在该秒第一次取号时调用一次
     */
    public String paymentNo(LongSupplier secondCount) {
        LocalDateTime now = LocalDateTime.now();
        String unit = SECOND.format(now);
        long seq = paymentCounter.next(unit, secondCount, PAYMENT_MAX);
        return "P" + unit + digits(seq, 3);
    }

    /** 补零到固定位宽；用 Locale.ROOT 避免某些区域设置把数字换成别的字形 */
    private static String digits(long seq, int width) {
        return String.format(Locale.ROOT, "%0" + width + "d", seq);
    }

    /**
     * 时间单位内的自增计数器。
     *
     * <p>只保留「当前时间单位」一个值，不按单位建 Map：order_no 一分钟一个键、
     * payment_no 一秒一个键，用 Map 会随时间无限堆积键。
     */
    private static final class Counter {

        private String unit;
        private long value;

        /**
         * @param currentUnit 当前时间单位（日 / 分钟 / 秒）
         * @param seed        该单位的起始值，单位切换时取一次
         * @param max         该单位的序号上限，用尽说明当天/当分钟的量级已超出编号位宽
         */
        synchronized long next(String currentUnit, LongSupplier seed, long max) {
            if (!currentUnit.equals(unit)) {
                unit = currentUnit;
                value = Math.max(seed.getAsLong(), 0L);
            }
            if (value >= max) {
                throw new IllegalStateException("号段已用尽，单位=" + currentUnit + "，上限=" + max);
            }
            return ++value;
        }
    }
}
