package com.campus.event.module.notice.convert;

import com.campus.event.module.notice.entity.Notice;
import com.campus.event.module.notice.vo.NoticeVO;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Entity 与 VO 互转。
 * <p>
 * Entity 不出 Service（文档 2.4.4）：Controller 只能看到这个类产出的 VO。
 */
public final class NoticeConverter {

    /** 文档 3.7：出参时间统一 yyyy-MM-dd HH:mm:ss */
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private NoticeConverter() {
    }

    public static NoticeVO toVO(Notice notice) {
        if (notice == null) {
            return null;
        }
        NoticeVO vo = new NoticeVO();
        vo.setId(notice.getId());
        vo.setType(notice.getType());
        vo.setTitle(notice.getTitle());
        vo.setContent(notice.getContent());
        vo.setEventId(notice.getEventId());
        vo.setReadFlag(notice.getReadFlag());
        vo.setCreatedAt(format(notice.getCreatedAt()));
        return vo;
    }

    public static List<NoticeVO> toVOList(List<Notice> notices) {
        return notices.stream().map(NoticeConverter::toVO).collect(Collectors.toList());
    }

    private static String format(LocalDateTime time) {
        return time == null ? null : DATE_TIME.format(time);
    }
}
