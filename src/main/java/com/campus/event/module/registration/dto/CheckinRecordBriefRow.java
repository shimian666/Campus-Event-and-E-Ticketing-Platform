package com.campus.event.module.registration.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 单张票的核验记录行（GET /api/registrations/{id}/checkin-record）。
 * <p>
 * <b>为什么由 M6 的 Mapper 只读联查 check_in_record，而不调 M8 的 CheckinService</b>：
 * M8 已经依赖 M6（核验要把报名改成 CHECKED_IN），若 M6 再反向调 M8，两个 Service 会形成
 * 构造器循环依赖，Spring 直接启动失败。文档 2.4.3 的约束是「写只走对方 Service」，
 * 只读联查是允许的，这里正好落在允许的一侧。
 * <p>
 * 一张票最多一条 SUCCESS（uk_checkin_registration），但可以有任意多条失败记录
 * （INVALID / EXPIRED / WRONG_SESSION / DUPLICATE 的 registration_id 为 NULL，不参与该唯一键）。
 */
@Data
public class CheckinRecordBriefRow {

    private Long id;
    /** SUCCESS / DUPLICATE / INVALID / EXPIRED / WRONG_SESSION */
    private String result;
    private String message;
    private String ticketCode;
    private LocalDateTime createdAt;

    // ---------- sys_user（核验员，脱敏后展示） ----------
    private String checkerName;
}
