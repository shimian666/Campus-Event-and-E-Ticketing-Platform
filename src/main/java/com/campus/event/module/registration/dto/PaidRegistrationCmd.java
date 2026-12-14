package com.campus.event.module.registration.dto;

import java.math.BigDecimal;

/**
 * M7 支付成功后生成报名的入参。
 * <p>
 * 为什么不直接把 {@code TicketOrder} 实体传进 M6：报名模块不该认识订单实体（文档 2.6 的依赖方向），
 * 而它真正需要的只有下面这几个值。用一个小 record 当边界，M7 改字段时不会牵连 M6。
 * <p>
 * <b>注意 amount 是订单成交金额，不是票种当前价格</b>：票种改价后，历史订单退款仍须按成交价退，
 * 所以这里由调用方（M7）从订单里取，M6 不再回查 ticket_type.price。
 *
 * @param userId      持票人
 * @param eventId     活动 id
 * @param sessionId   场次 id
 * @param ticketId    票种 id（registration.ticket_id）
 * @param amount      成交金额（付费票来自订单，免费票为 0.00）
 * @param idemKey     幂等键；付费票用 {@code ORDER:<orderNo>}，让「一订单一报名」在数据库层也有兜底
 */
public record PaidRegistrationCmd(Long userId,
                                  Long eventId,
                                  Long sessionId,
                                  Long ticketId,
                                  BigDecimal amount,
                                  String idemKey) {
}
