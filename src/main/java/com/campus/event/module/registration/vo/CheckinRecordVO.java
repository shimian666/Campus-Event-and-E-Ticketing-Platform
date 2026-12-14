package com.campus.event.module.registration.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 一张票的核验记录（文档 9.4.7 第 8 条）。
 *
 * <p>M8 落地前这条查询只会返回空列表，但接口与字段先按最终形态定好：
 * 前端票面页的「入场记录」区域不需要等 M8 再改一次。
 */
@Data
public class CheckinRecordVO {

    private Long id;

    private String ticketCode;

    /** SUCCESS / DUPLICATE / INVALID / EXPIRED / WRONG_SESSION */
    private String result;

    private String message;

    private String deviceInfo;

    /** 核验人姓名，取自 sys_user.real_name */
    private String checkerName;

    private LocalDateTime createdAt;
}
