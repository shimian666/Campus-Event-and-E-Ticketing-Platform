package com.campus.event.module.notice.service.impl;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.notice.convert.NoticeConverter;
import com.campus.event.module.notice.dto.BroadcastNoticeReq;
import com.campus.event.module.notice.dto.NoticeQueryReq;
import com.campus.event.module.notice.entity.Notice;
import com.campus.event.module.notice.enums.NoticeType;
import com.campus.event.module.notice.mapper.NoticeMapper;
import com.campus.event.module.notice.service.NoticeService;
import com.campus.event.module.notice.vo.NoticeVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * M9 站内通知实现。
 * <p>
 * 事务边界（文档 17.2）：只读方法加 @Transactional(readOnly = true)；
 * 写方法只有 broadcast 需要事务（单条 INSERT 其实也不必要，但保持「Service 写方法有事务」的统一形态）。
 * send() 故意**不加**事务注解，它要跟着调用方的事务走。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NoticeServiceImpl implements NoticeService {

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;
    /** 与 notice.title 列长度一致 */
    private static final int TITLE_MAX = 100;
    /** 与 notice.content 列长度一致 */
    private static final int CONTENT_MAX = 500;

    private final NoticeMapper noticeMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResult<NoticeVO> myNotices(Long userId, NoticeQueryReq req) {
        int page = normalizePage(req.getPage());
        int size = normalizeSize(req.getSize());
        Integer readFlag = normalizeReadFlag(req.getReadFlag());
        String type = normalizeType(req.getType());

        // 先算 total 再取当前页：total 与 records 必须用同一套过滤条件，否则翻到最后一页会缺数据
        long total = noticeMapper.countByUser(userId, type, readFlag);
        if (total == 0) {
            return PageResult.empty(page, size);
        }
        int offset = (page - 1) * size;
        List<Notice> rows = noticeMapper.selectPageByUser(userId, type, readFlag, offset, size);
        return PageResult.of(NoticeConverter.toVOList(rows), total, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public int unreadCount(Long userId) {
        return noticeMapper.countUnread(userId);
    }

    @Override
    public boolean markRead(Long userId, Long noticeId) {
        int affected = noticeMapper.markRead(noticeId, userId);
        if (affected == 0) {
            // 不区分「不存在」与「不是我的」：区分了等于告诉攻击者这个 id 存在（文档 3.4 越权防护）
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "通知不存在或无权操作");
        }
        return true;
    }

    @Override
    public int markAllRead(Long userId) {
        return noticeMapper.markAllRead(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long broadcast(BroadcastNoticeReq req) {
        NoticeType type = StringUtils.hasText(req.getType())
                ? NoticeType.fromCode(req.getType())
                : NoticeType.EVENT_CHANGED;

        Notice notice = new Notice();
        notice.setUserId(null);              // null = 广播
        notice.setEventId(req.getEventId());
        notice.setType(type.name());
        notice.setTitle(truncate(req.getTitle(), TITLE_MAX));
        notice.setContent(truncate(req.getContent(), CONTENT_MAX));
        notice.setReadFlag(0);
        noticeMapper.insert(notice);
        log.info("广播通知已发布 noticeId={} type={}", notice.getId(), type);
        return notice.getId();
    }

    @Override
    public void send(Long userId, Long eventId, NoticeType type, String title, String content) {
        try {
            Notice notice = new Notice();
            notice.setUserId(userId);
            notice.setEventId(eventId);
            notice.setType(type.name());
            notice.setTitle(truncate(title, TITLE_MAX));
            notice.setContent(truncate(content, CONTENT_MAX));
            notice.setReadFlag(0);
            noticeMapper.insert(notice);
        } catch (Exception e) {
            // 刻意吞掉：报名成功但通知没写进去，远好于报名失败（文档 12.1 / 17.2 明确要求）
            log.warn("站内通知写入失败，已忽略（不影响主流程） userId={} eventId={} type={}",
                    userId, eventId, type, e);
        }
    }

    @Override
    public void sendRegisterSuccess(Long userId, Long eventId, String eventTitle) {
        send(userId, eventId, NoticeType.REGISTER_SUCCESS, "报名成功",
                "你已成功报名「%s」，请提前 15 分钟入场，需携带校园卡。".formatted(nullSafe(eventTitle)));
    }

    @Override
    public void sendRefund(Long userId, Long eventId, String amount) {
        send(userId, eventId, NoticeType.REFUND, "退款到账",
                "退款 ¥%s 已原路退回，请注意查收。".formatted(nullSafe(amount)));
    }

    @Override
    public void sendEventChanged(Long userId, Long eventId, String eventTitle, String reason) {
        send(userId, eventId, NoticeType.EVENT_CHANGED, "「%s」有变更".formatted(nullSafe(eventTitle)),
                nullSafe(reason));
    }

    @Override
    public void sendEventReminder(Long userId, Long eventId, String eventTitle, String startTime) {
        send(userId, eventId, NoticeType.EVENT_REMINDER,
                "「%s」将于 %s 开始".formatted(nullSafe(eventTitle), nullSafe(startTime)),
                "请提前准备好电子票二维码，入场时出示。");
    }

    // ============================ 内部工具 ============================

    private static int normalizePage(Integer page) {
        return (page == null || page < 1) ? DEFAULT_PAGE : page;
    }

    private static int normalizeSize(Integer size) {
        if (size == null || size < 1) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }

    private static Integer normalizeReadFlag(Integer readFlag) {
        if (readFlag == null) {
            return null;
        }
        if (readFlag != 0 && readFlag != 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "已读标记只能是 0 或 1");
        }
        return readFlag;
    }

    /** 类型非法直接 10001，不做模糊匹配 */
    private static String normalizeType(String type) {
        return StringUtils.hasText(type) ? NoticeType.fromCode(type).name() : null;
    }

    /** 长度兜底：宁可截断也不让整条通知因为超长而插入失败（失败会被 send 吞掉，等于静默丢消息） */
    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max - 1) + "…";
    }

    private static String nullSafe(String text) {
        return StringUtils.hasText(text) ? text : "该活动";
    }
}
