package com.campus.event.module.notice.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.notice.dto.BroadcastNoticeReq;
import com.campus.event.module.notice.dto.NoticeQueryReq;
import com.campus.event.module.notice.enums.NoticeType;
import com.campus.event.module.notice.vo.NoticeVO;

/**
 * M9 站内通知 Service。
 * <p>
 * 依赖方向（文档 2.6）：M9 是末端模块，只被 M3 / M6 / M7 / M8 调用，**不反向依赖任何业务模块**，
 * 因此下面 send 系列方法只接收「已经算好的字符串」，不接收 Registration / TicketOrder 这类业务对象，
 * 避免把 M9 拖进别人的实体依赖里。
 */
public interface NoticeService {

    // ===================== 对外接口（Controller 用） =====================

    /** 我的通知列表：点对点 + 广播，按时间倒序分页 */
    PageResult<NoticeVO> myNotices(Long userId, NoticeQueryReq req);

    /** 未读数量（角标） */
    int unreadCount(Long userId);

    /** 标记单条已读；不存在或无权操作抛 10003 */
    boolean markRead(Long userId, Long noticeId);

    /** 全部标记已读，返回本次改变的条数 */
    int markAllRead(Long userId);

    /** 管理员广播，返回新通知 id */
    Long broadcast(BroadcastNoticeReq req);

    // ===================== 供其他模块调用 =====================

    /**
     * 写一条站内通知。
     * <p>
     * **通知失败绝不回滚业务事务**（文档 12.1 / 17.2）：内部 catch 掉异常只记 warn 日志。
     * 调用方通常在报名/支付事务的最后一步调用它，不要给它加 @Transactional，
     * 也不要用 REQUIRES_NEW——它必须跟着调用方事务走，成功一起成功、失败只丢通知。
     *
     * @param userId  接收人；传 null 表示广播
     * @param eventId 关联活动，可空
     */
    void send(Long userId, Long eventId, NoticeType type, String title, String content);

    /** M6：报名成功 */
    void sendRegisterSuccess(Long userId, Long eventId, String eventTitle);

    /** M7：退款到账 */
    void sendRefund(Long userId, Long eventId, String amount);

    /** M7 定时任务：订单超时被关闭（库存与名额已释放） */
    void sendOrderExpired(Long userId, Long eventId, String orderNo);

    /** M3：活动取消 / 场次改期 */
    void sendEventChanged(Long userId, Long eventId, String eventTitle, String reason);

    /** M9 定时任务：开场提醒；sessionTitle 可空（活动只有一个场次时不必显示） */
    void sendEventReminder(Long userId, Long eventId, String eventTitle, String sessionTitle, String startTime);

    /**
     * M9 定时任务：扫描并批量发送开场提醒，返回本轮发出的条数。
     * <p>
     * 把「扫描 + 逐条发送」放在 Service 而不是 Task 里，是因为 Task 层不该碰 SQL
     * （文档 3.5：task 只调 service）。发送本身走 {@link #send}，通知写失败只记日志，
     * 因此返回的条数是「尝试发送」的条数，不代表全部落库成功。
     */
    int sendUpcomingReminders();
}
