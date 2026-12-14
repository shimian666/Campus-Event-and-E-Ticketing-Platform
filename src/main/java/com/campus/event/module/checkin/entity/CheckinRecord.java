package com.campus.event.module.checkin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.event.module.checkin.enums.CheckinResult;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * check_in_record 映射（文档 11.6）。
 *
 * <p>两条不能改的约定：
 * <ul>
 *   <li>registrationId 成功时写报名 id，失败时必须写 NULL——失败记录带着匹配到的报名 id 会撞
 *       uk_checkin_registration，导致同一张票的第二次扫码记不下来；</li>
 *   <li>只写不改不删：现场纠纷靠它追溯「谁在几点拿什么码来扫过」，没有 updated_at 与 deleted。</li>
 * </ul>
 */
@Data
@TableName("check_in_record")
public class CheckinRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 被扫描的票码原文，即使伪造也原样留存 */
    private String ticketCode;

    /** 成功的记录才有值，失败记录恒为 null */
    private Long registrationId;

    /** 扫码时检票口选定的场次 */
    private Long sessionId;

    /** 执行核验的人 */
    private Long checkerId;

    private CheckinResult result;

    /** 给核验员看的提示文案 */
    private String message;

    /** 设备标识，用于纠纷追溯 */
    private String deviceInfo;

    private LocalDateTime createdAt;
}
