package com.campus.event.module.registration.dto;

/**
 * 新建报名的结果：只回 M7 真正要用的四个字段。
 * <p>
 * 支付接口的响应里 {@code data.registration} 就是这四个值（文档 10.4.2），前端拿它们
 * 跳「我的票夹」并直接展示票码。刻意不回整条 registration：订单与报名是两个模块，
 * 传实体等于把报名表的字段（version / deleted / active_session…）暴露给 M7。
 *
 * @param id             报名 id（回填 ticket_order.registration_id）
 * @param registrationNo 报名单号
 * @param ticketCode     电子票码
 * @param status         报名状态，新建时恒为 REGISTERED
 */
public record RegistrationTicket(Long id, String registrationNo, String ticketCode, String status) {
}
