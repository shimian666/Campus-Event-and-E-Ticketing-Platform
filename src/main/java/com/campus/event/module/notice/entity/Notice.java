package com.campus.event.module.notice.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内通知（notice 表）。
 * <p>
 * userId 为 null 表示广播；本表没有 deleted 列，所以不要给它加 @TableLogic。
 */
@Data
@TableName("notice")
public class Notice {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 接收人；null = 广播 */
    private Long userId;

    private Long eventId;

    /** 取值见 {@link com.campus.event.module.notice.enums.NoticeType} */
    private String type;

    private String title;

    private String content;

    /** 0 未读 / 1 已读 */
    private Integer readFlag;

    /** 库里有默认值 CURRENT_TIMESTAMP，插入时不赋值 */
    private LocalDateTime createdAt;
}
