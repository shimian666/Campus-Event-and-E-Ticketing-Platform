package com.campus.event.module.registration.rule;

import com.campus.event.module.registration.dto.RegistrationRow;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 判定口径的边界测试（文档 9.7）。
 * <p>
 * 这类规则最怕「差一分钟」的错：正好 2 小时整点该不该能取消、开场前 60 分钟整点该不该能入场。
 * 文档写的是「距开场 &gt; 2 小时」与闭区间 [start-60min, end_time]，
 * 所以边界值必须逐条钉死，不能只测「中间某个值」。
 */
class RegistrationRuleTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 20, 19, 0, 0);
    private static final LocalDateTime END = START.plusHours(2);

    /** 与 application.yaml 一致的默认值 */
    private final RegistrationRule rule = new RegistrationRule(60, 2);

    private RegistrationRow row(String status, Integer refundable) {
        RegistrationRow row = new RegistrationRow();
        row.setId(208L);
        row.setStatus(status);
        row.setRefundable(refundable);
        row.setStartTime(START);
        row.setEndTime(END);
        return row;
    }

    // ============================ 可取消 ============================

    @Test
    @DisplayName("可取消：距开场 3 小时、未签到、票种可退 → true")
    void canCancel_ok() {
        assertTrue(rule.canCancel(row("REGISTERED", 1), START.minusHours(3)));
    }

    @Test
    @DisplayName("可取消：正好距开场 2 小时整点 → false（文档要求「大于」）")
    void canCancel_exactlyAtBoundary() {
        assertFalse(rule.canCancel(row("REGISTERED", 1), START.minusHours(2)));
    }

    @Test
    @DisplayName("可取消：距开场 2 小时零 1 分 → true")
    void canCancel_oneMinuteBeforeBoundary() {
        assertTrue(rule.canCancel(row("REGISTERED", 1), START.minusHours(2).minusMinutes(1)));
    }

    @Test
    @DisplayName("可取消：已开场 → false")
    void canCancel_afterStart() {
        assertFalse(rule.canCancel(row("REGISTERED", 1), START.plusMinutes(1)));
    }

    @Test
    @DisplayName("可取消：票种 refundable=0 → false")
    void canCancel_notRefundable() {
        assertFalse(rule.canCancel(row("REGISTERED", 0), START.minusDays(1)));
    }

    @Test
    @DisplayName("可取消：已签到 → false（50003 的业务来源）")
    void canCancel_checkedIn() {
        assertFalse(rule.canCancel(row("CHECKED_IN", 1), START.minusDays(1)));
    }

    @Test
    @DisplayName("可取消：已取消 → false（避免重复回补库存与名额）")
    void canCancel_alreadyCancelled() {
        assertFalse(rule.canCancel(row("CANCELLED", 1), START.minusDays(1)));
    }

    // ============================ 可签到 ============================

    @Test
    @DisplayName("可签到：开场前 60 分钟整点 → true（闭区间左端）")
    void canCheckIn_leftBoundary() {
        assertTrue(rule.canCheckIn(row("REGISTERED", 1), START.minusMinutes(60)));
    }

    @Test
    @DisplayName("可签到：开场前 61 分钟 → false（还没到入场时间）")
    void canCheckIn_tooEarly() {
        assertFalse(rule.canCheckIn(row("REGISTERED", 1), START.minusMinutes(61)));
    }

    @Test
    @DisplayName("可签到：场次结束时刻 → true（闭区间右端）")
    void canCheckIn_rightBoundary() {
        assertTrue(rule.canCheckIn(row("REGISTERED", 1), END));
    }

    @Test
    @DisplayName("可签到：场次结束后 1 秒 → false")
    void canCheckIn_afterEnd() {
        assertFalse(rule.canCheckIn(row("REGISTERED", 1), END.plusSeconds(1)));
    }

    @Test
    @DisplayName("可签到：已签到 → false（防重复签到）")
    void canCheckIn_alreadyCheckedIn() {
        assertFalse(rule.canCheckIn(row("CHECKED_IN", 1), START));
    }

    // ============================ 二维码 ============================

    @Test
    @DisplayName("二维码：REGISTERED / CHECKED_IN 有效，其余一律失效")
    void canViewQrcode() {
        assertTrue(rule.canViewQrcode("REGISTERED"));
        assertTrue(rule.canViewQrcode("CHECKED_IN"));
        assertFalse(rule.canViewQrcode("CANCELLED"));
        assertFalse(rule.canViewQrcode("REFUNDED"));
        assertFalse(rule.canViewQrcode(null));
    }
}
