package com.campus.event.module.checkin.support;

import com.campus.event.module.checkin.dto.CheckinExportRow;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 签到名单 CSV 生成（GET /api/checkin/export，文档 13.4.2）。
 * <p>
 * 两个必须踩对的坑：
 * <ol>
 *   <li><b>BOM</b>：不写 {@code \uFEFF}，Excel 按 GBK 打开会把中文显示成乱码；
 *       这是文档点名要求的第一条。</li>
 *   <li><b>转义</b>：姓名/场次里出现英文逗号、双引号、换行时，字段必须用双引号包起来
 *       并把内部引号翻倍，否则整张表会错列。</li>
 * </ol>
 * 状态导出成中文（已报名/已签到/已取消/已退票）：这份文件是给现场点名的人看的，
 * 不是给程序解析的；程序要状态请走 JSON 接口。
 */
public final class CheckinCsv {

    /** Excel 识别 UTF-8 的标记，必须写在第一个字节 */
    private static final String BOM = "\uFEFF";

    private static final String HEADER = "报名单号,票码,姓名,学号,场次,票种,金额,状态,报名时间,签到时间";

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private CheckinCsv() {
    }

    public static byte[] build(List<CheckinExportRow> rows) {
        StringBuilder sb = new StringBuilder(BOM).append(HEADER).append("\r\n");
        for (CheckinExportRow row : rows) {
            sb.append(join(
                    row.getRegistrationNo(),
                    row.getTicketCode(),
                    row.getRealName(),
                    row.getStudentNo(),
                    row.getSessionTitle(),
                    row.getTicketTypeName(),
                    money(row.getAmount()),
                    statusText(row.getStatus()),
                    format(row.getCreatedAt()),
                    format(row.getCheckInTime())
            )).append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** 文件名按文档：event_21_registrations.csv */
    public static String fileName(Long eventId) {
        return "event_" + eventId + "_registrations.csv";
    }

    private static String join(String... fields) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(escape(fields[i]));
        }
        return line.toString();
    }

    private static String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        boolean needQuote = value.indexOf(',') >= 0
                || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0;
        if (!needQuote) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    private static String money(BigDecimal amount) {
        return (amount == null ? BigDecimal.ZERO : amount).toPlainString();
    }

    private static String format(LocalDateTime time) {
        return time == null ? "" : DATE_TIME.format(time);
    }

    private static String statusText(String status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case "REGISTERED" -> "已报名";
            case "CHECKED_IN" -> "已签到";
            case "CANCELLED" -> "已取消";
            case "REFUNDED" -> "已退票";
            default -> status;
        };
    }
}
