package com.campus.event.module.notice.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.notice.dto.BroadcastRequest;
import com.campus.event.module.notice.dto.NoticeQuery;
import com.campus.event.module.notice.entity.Notice;
import com.campus.event.module.notice.enums.NoticeType;
import com.campus.event.module.notice.mapper.NoticeMapper;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.notice.vo.NoticeVO;
import com.campus.event.module.notice.vo.RemindTargetVO;
import com.campus.event.security.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * M9 站内通知实现。
 *
 * <p>三条实现约定：
 * <ul>
 *   <li>{@link #notify} 不加 @Transactional：它只做一条 INSERT，有没有外层事务都只有一个连接；
 *       写失败时记日志后吞掉，业务照常提交（文档 12.1）。若把它标成 REQUIRED 并让异常外抛，
 *       一句文案超长就能把已经成功的报名回滚掉，方向就反了；</li>
 *   <li>字段长度按建表语句截断，不抛异常；</li>
 *   <li>读侧不做权限过滤之外的裁剪，广播的已读是全局语义，接口层不补偿（文档 12.5）。</li>
 * </ul>
 */
@Service
public class NoticeServiceImpl implements NoticeService {

    private static final Logger log = LoggerFactory.getLogger(NoticeServiceImpl.class);

    /** 与 schema.sql 的 VARCHAR 长度一致 */
    private static final int TITLE_MAX = 200;
    private static final int CONTENT_MAX = 1000;

    /** 提醒提前量与单批上限：每天跑一次，单次最多写 500 条（文档 18.1、18.2） */
    private static final int REMIND_AHEAD_HOURS = 24;
    private static final int REMIND_BATCH_SIZE = 500;

    /** 标题里的「明天 19:00」用短格式，正文里用完整日期，避免跨天歧义 */
    private static final DateTimeFormatter REMIND_TITLE_TIME = DateTimeFormatter.ofPattern("M月d日 HH:mm");
    private static final DateTimeFormatter REMIND_CONTENT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final NoticeMapper noticeMapper;

    public NoticeServiceImpl(NoticeMapper noticeMapper) {
        this.noticeMapper = noticeMapper;
    }

    @Override
    public void notify(Long userId, Long eventId, NoticeType type, String title, String content) {
        try {
            Notice notice = new Notice();
            notice.setUserId(userId);
            notice.setEventId(eventId);
            notice.setType(type);
            notice.setTitle(truncate(title, TITLE_MAX));
            notice.setContent(truncate(content, CONTENT_MAX));
            notice.setReadFlag(0);
            noticeMapper.insert(notice);
        } catch (RuntimeException e) {
            // 文档 12.1：通知是业务成功后的附带动作，写失败只留痕，不把异常抛回调用方
            log.warn("站内通知写入失败，业务不受影响 userId={} eventId={} type={}", userId, eventId, type, e);
        }
    }

    @Override
    public PageResult<NoticeVO> myNotices(NoticeQuery query) {
        Long userId = CurrentUser.id();
        IPage<NoticeVO> page = noticeMapper.selectMyPage(
                PageResult.toPage(query.getPage(), query.getSize()),
                userId,
                parseType(query.getType()),
                parseReadFlag(query.getReadFlag()));
        return PageResult.of(page);
    }

    @Override
    public long unreadCount() {
        return noticeMapper.countUnread(CurrentUser.id());
    }

    @Override
    public void markRead(Long id) {
        // 影响 0 行：通知不存在，或属于别人（广播除外），两种情形统一 10003，不泄露他人数据是否存在
        if (noticeMapper.markRead(id, CurrentUser.id()) == 0) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "通知不存在或不属于你");
        }
    }

    @Override
    public int markAllRead() {
        return noticeMapper.markAllRead(CurrentUser.id());
    }

    @Override
    public Long broadcast(BroadcastRequest request) {
        Notice notice = new Notice();
        // user_id 留空：NULL 即广播，查询侧用 OR user_id IS NULL 命中，不给每个用户写一行
        notice.setUserId(null);
        notice.setEventId(request.getEventId());
        // notice.type 只有四个取值（文档 12.2「按类型筛选：4 种类型过滤」），
        // 广播没有独立类型，归到 EVENT_CHANGED 这个「系统主动告知」的类型下
        notice.setType(NoticeType.EVENT_CHANGED);
        notice.setTitle(truncate(request.getTitle().trim(), TITLE_MAX));
        notice.setContent(truncate(request.getContent(), CONTENT_MAX));
        notice.setReadFlag(0);
        noticeMapper.insert(notice);
        return notice.getId();
    }

    /**
     * 开场提醒不标 @Transactional：一次批量 INSERT 本身就是原子的，
     * 扫描与写入之间即使有报名被取消，最多多发一条提醒，不会留下半批数据。
     */
    @Override
    public int sendStartReminders() {
        LocalDateTime from = LocalDateTime.now();
        LocalDateTime to = from.plusHours(REMIND_AHEAD_HOURS);

        List<RemindTargetVO> targets = noticeMapper.selectRemindTargets(from, to, REMIND_BATCH_SIZE);
        if (targets.isEmpty()) {
            return 0;
        }

        List<Notice> notices = new ArrayList<>(targets.size());
        for (RemindTargetVO target : targets) {
            Notice notice = new Notice();
            notice.setUserId(target.getUserId());
            notice.setEventId(target.getEventId());
            notice.setType(NoticeType.EVENT_REMINDER);
            notice.setTitle(truncate(remindTitle(target), TITLE_MAX));
            notice.setContent(truncate(remindContent(target), CONTENT_MAX));
            notice.setReadFlag(0);
            notices.add(notice);
        }
        return noticeMapper.insertBatch(notices);
    }

    private static String remindTitle(RemindTargetVO target) {
        return "「" + nullSafe(target.getEventTitle()) + "」将于 "
                + REMIND_TITLE_TIME.format(target.getStartTime()) + " 开始";
    }

    private static String remindContent(RemindTargetVO target) {
        StringBuilder content = new StringBuilder();
        content.append("你报名的「").append(nullSafe(target.getEventTitle())).append("」");
        content.append(nullSafe(target.getSessionTitle()));
        content.append(" 将于 ").append(REMIND_CONTENT_TIME.format(target.getStartTime())).append(" 开始");
        if (target.getVenueName() != null && !target.getVenueName().isBlank()) {
            content.append("，地点：").append(target.getVenueName());
        }
        content.append("，请提前 15 分钟入场并出示电子票。");
        return content.toString();
    }

    private NoticeType parseType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return NoticeType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "type 只能是 REGISTER_SUCCESS、EVENT_CHANGED、EVENT_REMINDER 或 REFUND");
        }
    }

    /** readFlag 只接受 0 / 1：传 2 当作「全部」会静默返回全量，不如直接报错 */
    private Integer parseReadFlag(Integer raw) {
        if (raw == null) {
            return null;
        }
        if (raw != 0 && raw != 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "readFlag 只能是 0 或 1");
        }
        return raw;
    }

    private static String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
