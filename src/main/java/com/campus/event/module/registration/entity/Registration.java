package com.campus.event.module.registration.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.event.module.registration.enums.RegistrationStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * registration 映射，对应 schema.sql 的建表语句（文档 9.8）。
 *
 * <p>三个必须注意的点：
 * <ul>
 *   <li>刻意不声明 active_session：它是 STORED 生成列，MySQL 不允许显式写入，
 *       实体里带上它会让 insert 直接报错；</li>
 *   <li>quantity 恒为 1（ck_reg_quantity_one），一张票一个码，核验端才能判断放行几个人；</li>
 *   <li>取消不用 deleted，用 status：旧记录要留给统计「报名后又取消」。</li>
 * </ul>
 */
@Data
@TableName("registration")
public class Registration {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 对外单号，R + yyyyMMdd + 6 位日内序号 */
    private String registrationNo;

    /** 二维码内容，全局唯一；不含用户 id、姓名、学号 */
    private String ticketCode;

    private Long userId;

    private Long eventId;

    private Long sessionId;

    /** ticket_type.id */
    private Long ticketId;

    /** 固定 1，由 CHECK 约束保证 */
    private Integer quantity;

    /** 实付金额，免费票为 0.00 */
    private BigDecimal amount;

    private RegistrationStatus status;

    /** 幂等键，可空；为空时不参与唯一比较 */
    private String idempotencyKey;

    private LocalDateTime checkInTime;

    private LocalDateTime cancelledAt;

    /** 由手写 SQL 的 version = version + 1 维护 */
    private Integer version;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
