package com.campus.event.module.notice.service;

import com.campus.event.module.notice.enums.NoticeType;

/**
 * M9 站内通知的写入入口。
 *
 * <p>契约（M3、M6、M7、M8 会直接调用，签名不要随意改）：
 * <ul>
 *   <li>只接收「已经算好的参数」，不接收业务对象，避免循环依赖（文档 2.6）；</li>
 *   <li>传播行为 REQUIRED：通知与业务同生共死，报名成功但通知没写进去要一起回滚；</li>
 *   <li>本接口只负责写。列表、未读数、已读标记属于 M9 的读接口，落地时另加方法。</li>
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
}
