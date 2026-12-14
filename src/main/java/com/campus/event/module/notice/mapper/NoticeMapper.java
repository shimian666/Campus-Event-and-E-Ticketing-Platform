package com.campus.event.module.notice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.notice.entity.Notice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 通知 Mapper（SQL 见 resources/mapper/notice/NoticeMapper.xml）。
 * <p>
 * 只放 notice 自己的 SQL；跨模块取数据一律走对方 Service，不允许在这里 JOIN 别人的业务表。
 */
@Mapper
public interface NoticeMapper extends BaseMapper<Notice> {

    /**
     * 我的通知分页：点对点 + 广播（user_id = ? OR user_id IS NULL），按时间倒序。
     * 分页用 LIMIT/OFFSET，不在内存里切页（文档 3.3）。
     */
    List<Notice> selectPageByUser(@Param("userId") Long userId,
                                  @Param("type") String type,
                                  @Param("readFlag") Integer readFlag,
                                  @Param("offset") int offset,
                                  @Param("size") int size);

    long countByUser(@Param("userId") Long userId,
                     @Param("type") String type,
                     @Param("readFlag") Integer readFlag);

    /** 未读数：含广播，只算 read_flag = 0 */
    int countUnread(@Param("userId") Long userId);

    /**
     * 标记单条已读。WHERE 里不放 read_flag = 0：
     * MySQL Connector/J 默认 useAffectedRows=false，UPDATE 返回的是**匹配行数**，
     * 因此重复标记同一状态仍返回 1，接口天然幂等（文档 12.5 的写法即如此）。
     */
    int markRead(@Param("id") Long id, @Param("userId") Long userId);

    /** 全部已读，返回受影响条数 */
    int markAllRead(@Param("userId") Long userId);
}
