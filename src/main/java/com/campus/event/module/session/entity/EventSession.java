package com.campus.event.module.session.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.event.module.session.enums.SessionStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * event_session 映射，对应 schema.sql 第 91 行起的建表语句。
 *
 * <p>四个注意点（文档 7.6）：
 * <ul>
 *   <li>venue_id 可空：线上活动不挂场地，冲突检测直接跳过，外键也会跳过 NULL；</li>
 *   <li>venue_name 是冗余副本，列表与详情免 JOIN；创建/修改时随 venue_id 一起写；</li>
 *   <li>booked 由 M6 用 {@code booked = booked + 1} 扣减，本模块只读它做容量校验，
 *       从不覆盖写——用 updateById 整行回写会把并发报名的计数冲掉；</li>
 *   <li>version 由手写 SQL 的 {@code version = version + 1} 维护，
 *       不配 @Version（见 MybatisPlusConfig 的注释）。</li>
 * </ul>
 */
@Data
@TableName("event_session")
public class EventSession {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long eventId;

    /** 场次名称，如「第一场 19:00」，同一活动内不要求唯一 */
    private String title;

    /** 场地 id，线上活动为 null */
    private Long venueId;

    /** 场地名称冗余副本，随 venue_id 一起写入 */
    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** 场次总名额，报名时与票种库存两层同时扣减 */
    private Integer capacity;

    /** 已报名人数，由 M6 原子累加；本模块只读 */
    private Integer booked;

    private SessionStatus status;

    /** 乐观锁版本号，每次写入 +1 */
    private Integer version;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
