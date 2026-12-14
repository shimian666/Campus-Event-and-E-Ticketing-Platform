package com.campus.event.module.notice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.event.module.notice.entity.Notice;
import com.campus.event.module.notice.enums.NoticeType;
import com.campus.event.module.notice.vo.NoticeVO;
import com.campus.event.module.notice.vo.RemindTargetVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * notice 的读写入口。
 *
 * <p>三条固定写法：
 * <ul>
 *   <li>读列表与未读数一律是 {@code (user_id = ? OR user_id IS NULL)}：
 *       user_id 为 NULL 是广播（文档 12.1），不能用等值条件，也不能把广播拆成每人一行；</li>
 *   <li>已读用条件 UPDATE，影响 0 行说明通知不存在或不属于本人，绝不先查后改；</li>
 *   <li>广播的 read_flag 只有一份，一个人标记已读对所有人可见——这是本表结构的已知简化（文档 12.5），
 *       不是缺陷，接口层不需要为它补偿。</li>
 * </ul>
 */
@Mapper
public interface NoticeMapper extends BaseMapper<Notice> {

    /** 我的通知：点对点 + 广播，按时间倒序分页，type / readFlag 可空。 */
    IPage<NoticeVO> selectMyPage(IPage<?> page,
                                 @Param("userId") Long userId,
                                 @Param("type") NoticeType type,
                                 @Param("readFlag") Integer readFlag);

    /** 未读数，口径与列表完全一致（含广播）。 */
    long countUnread(@Param("userId") Long userId);

    /** 单条已读：本人或广播才会命中。 */
    int markRead(@Param("id") Long id, @Param("userId") Long userId);

    /** 全部已读，返回实际更新条数。 */
    int markAllRead(@Param("userId") Long userId);

    /**
     * 待发开场提醒的报名：24 小时内开场、状态 REGISTERED、且同一用户同一活动尚无 EVENT_REMINDER。
     *
     * <p>排除已提醒用 NOT EXISTS 而不是在 Java 里比对——任务每天跑一次，
     * 重复执行不能重复写通知，这个判断必须和查询在同一条语句里完成。
     */
    List<RemindTargetVO> selectRemindTargets(@Param("from") LocalDateTime from,
                                             @Param("to") LocalDateTime to,
                                             @Param("limit") int limit);

    /** 批量写提醒：一条 INSERT 多组 VALUES，避免逐条往返。 */
    int insertBatch(@Param("list") List<Notice> list);
}
