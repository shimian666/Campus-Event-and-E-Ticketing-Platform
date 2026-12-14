package com.campus.event.module.order.support;

import com.campus.event.module.order.dto.OrderRow;
import com.campus.event.module.order.enums.OrderStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 订单规则判定（可支付 / 可取消 / 可退款 + 超时时长）。
 * <p>
 * 与 {@code RegistrationRule} 同样的理由：这些判定同时被「我的订单」下发布尔值、详情页、
 * 三个动作接口、定时关单与（未来的）智能体工具使用。任何一处自己写 if，就会出现
 * 「列表说能退、点进去退不了」——文档点名的返工原因。
 */
@Component
public class OrderRule {

    /** 待支付保留时长（分钟），文档 18.3 order.expire-minutes = 15 */
    private final int expireMinutes;

    public OrderRule(@Value("${order.expire-minutes:15}") int expireMinutes) {
        this.expireMinutes = expireMinutes;
    }

    /** 下单时刻 + N 分钟 = 支付截止时间；写进 ticket_order.expire_time，定时关单以它为唯一依据 */
    public LocalDateTime expireTime(LocalDateTime now) {
        return now.plusMinutes(expireMinutes);
    }

    /** 可支付：PENDING 且仍在时限内（过期要先被关单，不能直接付） */
    public boolean canPay(OrderRow row, LocalDateTime now) {
        if (row == null || !OrderStatus.PENDING.name().equals(row.getStatus())) {
            return false;
        }
        return row.getExpireTime() == null || now.isBefore(row.getExpireTime());
    }

    /** 可取消：只有 PENDING。已支付要退款（走退款接口），不是取消 */
    public boolean canCancel(OrderRow row) {
        return row != null && OrderStatus.PENDING.name().equals(row.getStatus());
    }

    /**
     * 可退款（文档 9.7「可退票」+ 10.4.5 校验表）：
     * 订单 PAID、报名仍是 REGISTERED（未签到）、票种 refundable=1、场次还没开始。
     * <p>
     * 四条缺一不可。少判「未签到」会让已入场的人退到钱；少判「场次未开始」会让演出结束后
     * 还能全额退款；少判 refundable 会把「不可退票」的承诺变成空话。
     */
    public boolean canRefund(OrderRow row, LocalDateTime now) {
        if (row == null || !OrderStatus.PAID.name().equals(row.getStatus())) {
            return false;
        }
        if (!"REGISTERED".equals(row.getRegistrationStatus())) {
            return false;
        }
        if (row.getRefundable() == null || row.getRefundable() != 1) {
            return false;
        }
        return row.getStartTime() != null && now.isBefore(row.getStartTime());
    }
}
