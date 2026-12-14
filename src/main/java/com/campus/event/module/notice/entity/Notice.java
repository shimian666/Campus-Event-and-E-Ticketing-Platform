package com.campus.event.module.notice.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.event.module.notice.enums.NoticeType;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * notice 映射，对应 schema.sql 的站内通知表。
 *
 * <p>user_id 为 NULL 表示广播（管理员发全体通知），event_id 为 NULL 表示与具体活动无关。
 * 未读判断只看 read_flag，不做单独计数表——列表接口用 COUNT(read_flag = 0) 直接算。
 */
@Data
@TableName("notice")
public class Notice {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 接收人；NULL 表示广播 */
    private Long userId;

    private Long eventId;

    private NoticeType type;

    private String title;

    private String content;

    /** 0 未读 / 1 已读 */
    private Integer readFlag;

    private LocalDateTime createdAt;
}
