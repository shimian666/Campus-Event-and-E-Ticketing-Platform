package com.campus.event.common.util;

/**
 * 脱敏工具。文档 19.1 S11：手机号中间四位打码，日志与列表一律用脱敏值。
 */
public final class Masker {

    private Masker() {
    }

    /**
     * 13800001234 → 138****1234；长度不足 7 位时整体打码，避免泄露短号。
     */
    public static String phone(String phone) {
        if (phone == null || phone.isBlank()) {
            return phone;
        }
        if (phone.length() < 7) {
            return "****";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
