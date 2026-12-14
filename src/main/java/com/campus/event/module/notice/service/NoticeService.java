package com.campus.event.module.notice.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.notice.dto.BroadcastRequest;
import com.campus.event.module.notice.dto.NoticeQuery;
import com.campus.event.module.notice.enums.NoticeType;
import com.campus.event.module.notice.vo.NoticeVO;

/**
 * M9 站内通知服务，对应需求文档第 12 章。
 *
 * <p>契约（M3、M6、M7 与定时任务会直接调用，签名不要随意改）：
 * <ul>
 *   <li>{@link #notify} 只接收「已经算好的参数」，不接收业务对象，避免循环依赖（文档 2.6）；</li>
 *   <li>通知失败不回滚业务事务（文档 12.1）：写库异常在实现里记日志后吞掉。
 *       报名成功但通知没写进去，比报名成功被一句超长文案回滚掉要好得多；</li>
 *   <li>读侧四个方法只服务当前登录用户，userId 从 CurrentUser 取，不接受前端传入；</li>
 *   <li>本模块只碰 notice 表，不反向依赖任何业务模块。</li>
 * </ul>
 */
public interface NoticeService {

    /**
     * 给单个用户写一条通知。
     *
     * @param userId  接收人
     * @param eventId 关联活动，可为空
     * @param type    通知类型
     * @param title   标题，最长 200
     * @param content 正文，最长 1000，超出截断
     */
    void notify(Long userId, Long eventId, NoticeType type, String title, String content);

    /**
     * 我的通知列表（文档 12.4）：点对点 + 广播，按时间倒序分页。
     *
     * @throws com.campus.event.common.exception.BizException 20001 未登录、10001 type / readFlag 取值非法
     */
    PageResult<NoticeVO> myNotices(NoticeQuery query);

    /** 未读数量（文档 12.4 的 {@code GET /api/notices/unread-count}），含广播。 */
    long unreadCount();

    /**
     * 标记单条已读（文档 12.5）：本人或广播才允许。
     *
     * @throws com.campus.event.common.exception.BizException 10003 通知不存在或不属于本人
     */
    void markRead(Long id);

    /** 全部标记已读，返回实际更新条数。 */
    int markAllRead();

    /**
     * 管理员广播（文档 12.2，P2）：只写一行 user_id 为 NULL 的通知，不按用户展开。
     *
     * @return 新建通知的 id
     */
    Long broadcast(BroadcastRequest request);

    /**
     * 开场提醒（文档 18.1 的 EventRemindTask）：24 小时内开场、状态 REGISTERED、
     * 且尚无 EVENT_REMINDER 的报名，批量写一条提醒。重复执行不会重复写。
     *
     * @return 本次写入条数
     */
    int sendStartReminders();
}
