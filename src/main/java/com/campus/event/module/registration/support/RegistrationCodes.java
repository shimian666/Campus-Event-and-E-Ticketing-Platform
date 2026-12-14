package com.campus.event.module.registration.support;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 报名单号与票码生成（文档 9.4.6）。
 * <p>
 * 两条格式是硬约定，前端与核验端都按它做展示/校验：
 * <ul>
 *   <li>{@code registration_no}：R + yyyyMMdd + 6 位日内序号，如 R20261213000208；</li>
 *   <li>{@code ticket_code}：EVT + 12 位 Base32（去掉易混的 0/O/1/I），如 EVT7K3M9Q2XB5N8。</li>
 * </ul>
 * <b>绝不能用自增 id 拼票码</b>：那等于把报名量与报名顺序印在二维码里，扫一张票就知道
 * 「这个活动一共卖了多少、我是第几个买的」。
 * <p>
 * 生成不等于唯一：日内序号靠「当日计数 + 1」推断，并发下必然撞号；票码靠随机数，
 * 理论上也会撞。唯一性由 {@code uk_reg_no / uk_reg_ticket_code} 保证，Service 侧
 * 捕获 DuplicateKeyException 后换号重试（最多 3 次），这与文档 9.4.6 的口径一致。
 */
public final class RegistrationCodes {

    /** Base32 字母表：去掉 0 / O / 1 / I，避免人工口述票码时读错 */
    private static final char[] BASE32 = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private static final int TICKET_CODE_LENGTH = 12;
    private static final String TICKET_PREFIX = "EVT";
    private static final String REGISTRATION_PREFIX = "R";

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private static final SecureRandom RANDOM = new SecureRandom();

    private RegistrationCodes() {
    }

    /**
     * 当日序号前缀，用于 {@code COUNT(*)} 查当日已用号数。
     *
     * @param now 当前时间
     * @return 如 {@code R20261213}
     */
    public static String dayPrefix(LocalDateTime now) {
        return REGISTRATION_PREFIX + DAY.format(now);
    }

    /**
     * @param now        下单/支付时刻
     * @param todayCount 当日已存在的报名数（不含本次）
     * @param attempt    第几次尝试；重试时错开序号，避免「撞了唯一键还生成同一个号」
     */
    public static String registrationNo(LocalDateTime now, long todayCount, int attempt) {
        long sequence = todayCount + 1 + (long) attempt * 97;
        // 日内序号固定 6 位，超 6 位时截断低位：本项目量级（单日 < 百万）不会触发
        long bounded = sequence % 1_000_000L;
        return dayPrefix(now) + String.format("%06d", bounded);
    }

    /** 新票码：EVT + 12 位 Base32 */
    public static String ticketCode() {
        StringBuilder builder = new StringBuilder(TICKET_PREFIX.length() + TICKET_CODE_LENGTH);
        builder.append(TICKET_PREFIX);
        for (int i = 0; i < TICKET_CODE_LENGTH; i++) {
            builder.append(BASE32[RANDOM.nextInt(BASE32.length)]);
        }
        return builder.toString();
    }
}
