package com.campus.event.common.constant;

/**
 * 跨模块共用的业务常量（文档 2.4.1：common/constant 放角色、订单、核验三类常量）。
 *
 * <p>只放「两个以上模块必须取同一个值」的东西。只在一个模块内部用到的数字写在那个模块里，
 * 不往这里堆——公共层一旦变成杂物间，改一个值就不知道会影响谁。
 *
 * <p>角色不在这里：它是枚举 {@code com.campus.event.module.user.enums.UserRole}，
 * 有类型检查比字符串常量安全。
 *
 * <p>这里的数值与需求文档 18.3 的 application 配置片段一致。课程项目先按常量落地，
 * 需要现场调参时再整体抽成 @ConfigurationProperties，不要一处读常量一处读 yaml。
 */
public final class BizConstants {

    private BizConstants() {
    }

    // ---------- 幂等（文档 3.5） ----------

    /** 报名、下单、支付回调三个接口读取的幂等请求头，前端每次用户动作生成一个 UUID */
    public static final String IDEMPOTENCY_HEADER = "Idempotency-Key";

    // ---------- 订单与支付（文档 10.1、18.3） ----------

    /** 下单后多少分钟未支付由 OrderExpireTask 关单并回补库存 */
    public static final int ORDER_EXPIRE_MINUTES = 15;

    /** 超时关单每一批处理的订单数，逐单独立事务（文档 18.2） */
    public static final int ORDER_EXPIRE_BATCH_SIZE = 200;

    /** 开场前多少小时停止用户主动取消订单 / 退票 */
    public static final int CANCEL_BEFORE_START_HOURS = 2;

    // ---------- 现场核验（文档 11.4.2、18.3） ----------

    /** 开场前多少分钟可以开始入场，即入场时间窗的左边界 */
    public static final int CHECKIN_EARLY_MINUTES = 60;

    /** 场次结束后还可入场多少分钟，0 表示结束后立即关闭核验 */
    public static final int CHECKIN_LATE_MINUTES = 0;
}
