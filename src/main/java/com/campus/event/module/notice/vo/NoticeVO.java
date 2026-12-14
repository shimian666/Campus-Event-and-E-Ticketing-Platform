package com.campus.event.module.notice.vo;

import com.campus.event.module.notice.enums.NoticeType;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通知列表项（文档 12.4 的 {@code records} 元素）。
 *
 * <p>字段与文档给出的 JSON 一一对应：id / type / title / content / eventId / readFlag / createdAt。
 * 不返回 user_id——列表接口只会取到本人的与广播的，返回接收人没有意义，
 * 反而会在广播的场合暴露「这条通知是给谁的」这个错误暗示。
 */
@Data
public class NoticeVO {

    private Long id;

    private NoticeType type;

    private String title;

    private String content;

    private Long eventId;

    /** 0 未读 / 1 已读 */
    private Integer readFlag;

    private LocalDateTime createdAt;
}
