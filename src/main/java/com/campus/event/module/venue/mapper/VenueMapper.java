package com.campus.event.module.venue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.venue.entity.Venue;
import com.campus.event.module.venue.vo.VenueConflictVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * venue 的读写入口。
 *
 * <p>常规增删改查走 BaseMapper（逻辑删除由全局配置附加 deleted = 0）；
 * 下面三个方法与 event_session 有关，是文档 5.4.3 / 5.4.4 明确要求由本模块承担的只读投影：
 * 删除前的引用检查与场次创建前的时段预检。M4 落地后，冲突判定的权威实现会移到
 * SessionService，这里的查询保留给预检与前端提示，两边判定口径必须保持一致
 * （半开区间重叠：start_time &lt; endTime AND end_time &gt; startTime）。
 */
@Mapper
public interface VenueMapper extends BaseMapper<Venue> {

    /**
     * 统计该场地尚未结束的场次数，用于删除前的引用检查（文档 5.4.3）。
     */
    long countUnfinishedSessions(@Param("venueId") Long venueId);

    /**
     * 该场地未结束场次里的最大已报名数，用于修改容量时的下限校验（文档 5.5）。
     * 没有场次时返回 0。
     */
    int maxBookedInUnfinishedSessions(@Param("venueId") Long venueId);

    /**
     * 指定时间段内与该场地重叠的未结束场次，用于可用性预检（文档 5.4.4）。
     */
    List<VenueConflictVO> selectConflicts(@Param("venueId") Long venueId,
                                          @Param("startTime") LocalDateTime startTime,
                                          @Param("endTime") LocalDateTime endTime);
}
