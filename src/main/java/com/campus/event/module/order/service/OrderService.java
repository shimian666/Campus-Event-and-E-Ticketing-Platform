package com.campus.event.module.order.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.order.dto.CreateOrderReq;
import com.campus.event.module.order.dto.OrderQueryReq;
import com.campus.event.module.order.vo.OrderCreateVO;
import com.campus.event.module.order.vo.OrderDetailVO;
import com.campus.event.module.order.vo.OrderSummaryVO;
import com.campus.event.module.order.vo.PaymentVO;

import java.util.List;

/**
 * M7 订单（文档 10.3 的 1/2/3/6/7/8 号接口 + 超时关单）。
 * <p>
 * 支付相关的两个接口（发起支付、支付回调）在 {@link PaymentService}：
 * 它们的事务边界是「流水 + 报名 + 订单回填」，与「订单本身的状态流转」不是同一批写操作，
 * 混在一个类里会让事务注解失去意义（一个类里两个 @Transactional 方法互相调用不生效）。
 */
public interface OrderService {

    /**
     * 付费票下单（文档 10.4.1）：校验 → 扣库存 → 占名额 → 写订单与明细快照 → 写 expire_time。
     * <p>
     * <b>库存扣在「下单」而不是「支付」</b>（文档 10.1）：支付后才扣会出现「付完钱被告知售罄」，
     * 这是最不可接受的体验；代价是必须有回收机制，于是有了 expire_time 与定时关单。
     *
     * @throws com.campus.event.common.exception.BizDataException 60002，data 里带已有订单的 id 与截止时间
     */
    OrderCreateVO create(Long userId, CreateOrderReq req);

    /** 我的订单（可按状态筛选，分页） */
    PageResult<OrderSummaryVO> myOrders(Long userId, OrderQueryReq req);

    /** 订单详情：本人 / ADMIN；不存在 60001，越权 20003 */
    OrderDetailVO detail(Long userId, String role, Long id);

    /** 取消未支付订单（本人 / ADMIN）：回补库存与名额 */
    OrderSummaryVO cancel(Long userId, String role, Long id);

    /**
     * 退款（本人 / ADMIN，模拟即时通过）。
     * <p>
     * 五步顺序固定（文档 10.4.5）：订单 → 报名 → 流水 → 库存 → 名额，
     * 顺序反了会让「报名已退但订单还 PAID」，对账时两表对不上。
     */
    OrderDetailVO refund(Long userId, String role, Long id, String reason);

    /** 某订单的支付流水列表（本人 / ADMIN） */
    List<PaymentVO> payments(Long userId, String role, Long id);

    /**
     * 超时关单（OrderExpireTask 每分钟调一次）：扫描 PENDING 且 expire_time &lt; now 的订单，
     * 逐单置 EXPIRED 并回补库存与名额。
     *
     * @return 本次实际关闭的订单数
     */
    int expireOverdue();
}
