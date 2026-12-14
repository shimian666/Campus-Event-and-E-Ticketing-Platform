package com.campus.event.module.notice.service.impl;

import com.campus.event.module.notice.entity.Notice;
import com.campus.event.module.notice.enums.NoticeType;
import com.campus.event.module.notice.mapper.NoticeMapper;
import com.campus.event.module.notice.service.NoticeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 通知写入实现。
 *
 * <p>字段长度按建表语句截断，不抛异常：通知是业务成功后的附带动作，
 * 不能因为一句文案超长把已经成功的报名回滚掉。
 */
@Service
public class NoticeServiceImpl implements NoticeService {

    /** 与 schema.sql 的 VARCHAR 长度一致 */
    private static final int TITLE_MAX = 200;
    private static final int CONTENT_MAX = 1000;

    private final NoticeMapper noticeMapper;

    public NoticeServiceImpl(NoticeMapper noticeMapper) {
        this.noticeMapper = noticeMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void notify(Long userId, Long eventId, NoticeType type, String title, String content) {
        Notice notice = new Notice();
        notice.setUserId(userId);
        notice.setEventId(eventId);
        notice.setType(type);
        notice.setTitle(truncate(title, TITLE_MAX));
        notice.setContent(truncate(content, CONTENT_MAX));
        notice.setReadFlag(0);
        noticeMapper.insert(notice);
    }

    private String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }
}
