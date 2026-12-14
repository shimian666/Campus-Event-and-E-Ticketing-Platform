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

    /**
     * 姓名只留姓氏：张三 → 张*。单字姓名原样返回，空值给「同学」（文档 11.4.1 的 holderName）。
     *
     * <p>票面、核验结果、核验记录列表三处都要显示持票人，规则必须一致，
     * 因此放在公共层，不在各模块各写一份。
     */
    public static String name(String realName) {
        if (realName == null || realName.isBlank()) {
            return "同学";
        }
        String trimmed = realName.trim();
        return trimmed.length() == 1 ? trimmed : trimmed.substring(0, 1) + "*";
    }
}
