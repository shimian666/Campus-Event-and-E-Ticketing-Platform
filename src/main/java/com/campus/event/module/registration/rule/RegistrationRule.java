package com.campus.event.module.registration.rule;

import com.campus.event.module.registration.dto.RegistrationRow;
import com.campus.event.module.registration.enums.RegistrationStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 报名规则判定（文档 9.7「可取消 / 可签到的判定口径」）。
 * <p>
 * **为什么必须集中在一个类里**：这些规则同时被四个地方用到——票夹下发 canCancel/canCheckIn、
 * 详情/票面、取消接口、以及定时任务与智能体工具。分散写在各个 Controller 里，是文档点名的
 * 「本项目最常见的返工原因」：改一处忘一处，前端和后端就各说各话。
 * <p>
 * 时间窗与取消截止都读配置（文档 18.3），不硬编码：
 * {@code checkin.early-minutes=60}、{@code order.cancel-before-start-hours=2}。
 */
@Component
public class RegistrationRule {

    /** 开场前多少分钟允许入场（文档 18.3 checkin.early-minutes） */
    private final int checkinEarlyMinutes;

    /** 开场前多少小时停止取消（文档 9.7 / 18.3 order.cancel-before-start-hours） */
    private final int cancelBeforeStartHours;

    public RegistrationRule(@Value("${checkin.early-minutes:60}") int checkinEarlyMinutes,
                            @Value("${order.cancel-before-start-hours:2}") int cancelBeforeStartHours) {
        this.checkinEarlyMinutes = checkinEarlyMinutes;
        this.cancelBeforeStartHours = cancelBeforeStartHours;
    }

    /**
     * 可取消（文档 9.7 第一行）：
     * status = REGISTERED；场次未开始；票种 refundable=1；距开场 &gt; N 小时。
     * <p>
     * 付费票还要看订单状态（已支付未退款），这一条等 M7 落地后在 Service 里叠加，
     * 判定入口留在这里，不要在 Controller 里补。
     */
    public boolean canCancel(RegistrationRow row, LocalDateTime now) {
        if (row == null || row.getStartTime() == null) {
            return false;
        }
        if (!RegistrationStatus.REGISTERED.name().equals(row.getStatus())) {
            return false;
        }
        // 已开场：handing 现场票不允许临场取消（否则名额回补毫无意义）
        if (!now.isBefore(row.getStartTime())) {
            return false;
        }
        // 票种不可退（refundable = 0）
        if (row.getRefundable() == null || row.getRefundable() != 1) {
            return false;
        }
        // 「距开场 > N 小时」才可取消：注意是严格大于，正好 2 小时整点已经关闭
        LocalDateTime deadline = cancelDeadline(row.getStartTime());
        return deadline != null && now.isBefore(deadline);
    }

    /**
     * 取消截止时刻（开场前 N 小时）。
     * <p>
     * 与 {@link #checkInOpenTime} 同一思路：只回布尔的 {@link #canCancel} 没法告诉用户
     * 「是因为已签到、还是因为临近开场」，取消接口需要按原因给出不同提示，
     * 所以把边界单独暴露出来，口径仍只在这里定义一次。
     */
    public LocalDateTime cancelDeadline(LocalDateTime startTime) {
        return startTime == null ? null : startTime.minusHours(cancelBeforeStartHours);
    }

    /** 取消截止的小时数，供接口拼提示语（「开场前 2 小时停止取消」） */
    public int cancelBeforeStartHours() {
        return cancelBeforeStartHours;
    }

    /**
     * 可签到（文档 9.7 第二行）：status = REGISTERED，且 now 落在
     * [start_time - earlyMinutes, end_time] 闭区间内。
     * <p>
     * 用闭区间而不是「开场后 N 分钟」：场次结束前都还能入场，这是文档口径；
     * 真正的迟到控制放在核验模块（M8）的 result=EXPIRED 分支里，不在这里。
     */
    public boolean canCheckIn(RegistrationRow row, LocalDateTime now) {
        if (row == null || row.getStartTime() == null || row.getEndTime() == null) {
            return false;
        }
        if (!RegistrationStatus.REGISTERED.name().equals(row.getStatus())) {
            return false;
        }
        LocalDateTime openTime = checkInOpenTime(row.getStartTime());
        return !now.isBefore(openTime) && !now.isAfter(row.getEndTime());
    }

    /**
     * 入场时间窗的起点（开场前 N 分钟）。
     * <p>
     * M8 的扫码判定要区分「还没到点」与「已经结束」两种 EXPIRED，还要把 openedFrom 回给前端，
     * 所以不能只复用 {@link #canCheckIn} 的布尔结果——半径口径必须和它同源，
     * 否则 M6 的 canCheckIn 与 M8 的 EXPIRED 会出现「票夹说可入场、核验台说没到点」。
     */
    public LocalDateTime checkInOpenTime(LocalDateTime startTime) {
        return startTime == null ? null : startTime.minusMinutes(checkinEarlyMinutes);
    }

    /**
     * 二维码是否有效（文档 9.7 第三行）：status IN (REGISTERED, CHECKED_IN)。
     * 已取消 / 已退票的票码一律作废——票码一旦发出就不复用，避免已流出的截图仍然有效。
     */
    public boolean canViewQrcode(String status) {
        return RegistrationStatus.REGISTERED.name().equals(status)
                || RegistrationStatus.CHECKED_IN.name().equals(status);
    }
}
