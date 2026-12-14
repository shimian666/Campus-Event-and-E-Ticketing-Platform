package com.campus.event.module.venue.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.venue.dto.VenueQuery;
import com.campus.event.module.venue.dto.VenueSaveRequest;
import com.campus.event.module.venue.vo.VenueAvailabilityVO;
import com.campus.event.module.venue.vo.VenueVO;

import java.time.LocalDateTime;

/**
 * M2 场地服务：场地档案维护 + 建场次前的时段预检。
 *
 * <p>本模块不提供物理删除，删除一律是逻辑删除；已被未结束场次引用的场地拒绝删除（文档 5.1）。
 */
public interface VenueService {

    /**
     * 分页查询场地，支持关键词（名称/楼栋）、楼栋精确匹配、容量下限。
     */
    PageResult<VenueVO> page(VenueQuery query);

    /**
     * 场地详情。
     *
     * @throws com.campus.event.common.exception.BizException 10003 场地不存在或已删除
     */
    VenueVO detail(Long id);

    /**
     * 新增场地，名称唯一。
     *
     * @return 新场地 id
     * @throws com.campus.event.common.exception.BizException 10006 场地名称已存在
     */
    Long create(VenueSaveRequest request);

    /**
     * 修改场地。全量更新 name / building / capacity。
     *
     * @throws com.campus.event.common.exception.BizException 10003 场地不存在、10006 名称冲突、
     *                                                       10001 容量小于已有场次的已报名数
     */
    void update(Long id, VenueSaveRequest request);

    /**
     * 逻辑删除场地。
     *
     * @throws com.campus.event.common.exception.BizException 10003 场地不存在、
     *                                                       30006 仍被未结束场次引用
     */
    void delete(Long id);

    /**
     * 指定时间段是否可用，返回与之重叠的未结束场次（文档 5.4.4）。
     *
     * @throws com.campus.event.common.exception.BizException 10003 场地不存在、10001 时间区间非法
     */
    VenueAvailabilityVO availability(Long id, LocalDateTime startTime, LocalDateTime endTime);
}
