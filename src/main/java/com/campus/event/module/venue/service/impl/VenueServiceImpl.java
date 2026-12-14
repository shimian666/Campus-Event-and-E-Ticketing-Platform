package com.campus.event.module.venue.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.query.SortSpec;
import com.campus.event.common.query.SortWhitelist;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.venue.dto.VenueQuery;
import com.campus.event.module.venue.dto.VenueSaveRequest;
import com.campus.event.module.venue.entity.Venue;
import com.campus.event.module.venue.enums.VenueSortField;
import com.campus.event.module.venue.mapper.VenueMapper;
import com.campus.event.module.venue.service.VenueService;
import com.campus.event.module.venue.vo.VenueAvailabilityVO;
import com.campus.event.module.venue.vo.VenueConflictVO;
import com.campus.event.module.venue.vo.VenueVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 场地服务实现。
 *
 * <p>三条规则写在这里而不是散到 Controller：
 * <ul>
 *   <li>名称唯一：先查一次给出 10006，同时捕获 uk_venue_name 的 DuplicateKeyException，
 *       覆盖两个请求同时通过预查的极窄窗口；</li>
 *   <li>改容量不能小于未结束场次的最大已报名数，否则会出现「场地装不下已报名的人」；</li>
 *   <li>删除前统计未结束场次，大于 0 直接 30006 —— 外键只保证引用存在，
 *       不认逻辑删除也不认场次状态（文档 5.4.3）。</li>
 * </ul>
 */
@Service
public class VenueServiceImpl implements VenueService {

    private static final int KEYWORD_MAX_LENGTH = 50;

    /** 与列表接口的口径一致：不传 sort 时新录入的场地排在前面 */
    private static final SortSpec DEFAULT_SORT = new SortSpec("created_at", false);

    private final VenueMapper venueMapper;

    public VenueServiceImpl(VenueMapper venueMapper) {
        this.venueMapper = venueMapper;
    }

    @Override
    public PageResult<VenueVO> page(VenueQuery query) {
        SortSpec sort = SortWhitelist.parse(query.getSort(), VenueSortField.class, DEFAULT_SORT);

        Integer minCapacity = query.getMinCapacity();
        if (minCapacity != null && minCapacity < 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "minCapacity 不能为负数");
        }

        String building = trimToNull(query.getBuilding());
        String keyword = trimToNull(query.getKeyword());
        if (keyword != null && keyword.length() > KEYWORD_MAX_LENGTH) {
            keyword = keyword.substring(0, KEYWORD_MAX_LENGTH);
        }

        LambdaQueryWrapper<Venue> wrapper = Wrappers.<Venue>lambdaQuery()
                .eq(building != null, Venue::getBuilding, building)
                .ge(minCapacity != null, Venue::getCapacity, minCapacity);
        if (keyword != null) {
            String safe = keyword;
            wrapper.and(w -> w.like(Venue::getName, safe).or().like(Venue::getBuilding, safe));
        }
        // 列名来自白名单枚举，不含用户输入；lambda 链上没有 String 列名的 orderBy 重载，只能走 last
        wrapper.last("ORDER BY " + sort.orderBy());

        IPage<Venue> page = venueMapper.selectPage(
                PageResult.toPage(query.getPage(), query.getSize()), wrapper);
        return PageResult.of(page, VenueVO::of);
    }

    @Override
    public VenueVO detail(Long id) {
        return VenueVO.of(requireVenue(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VenueSaveRequest request) {
        String name = request.getName().trim();
        ensureNameAvailable(name, null);

        Venue venue = new Venue();
        venue.setName(name);
        venue.setBuilding(trimToNull(request.getBuilding()));
        venue.setCapacity(request.getCapacity());
        try {
            venueMapper.insert(venue);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.VENUE_NAME_EXISTS);
        }
        return venue.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, VenueSaveRequest request) {
        Venue existing = requireVenue(id);

        String name = request.getName().trim();
        if (!name.equals(existing.getName())) {
            ensureNameAvailable(name, id);
        }

        int maxBooked = venueMapper.maxBookedInUnfinishedSessions(id);
        if (request.getCapacity() < maxBooked) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "容量不能小于该场地未结束场次的最大已报名数（" + maxBooked + " 人）");
        }

        // 用 UpdateWrapper 而不是 updateById：building 传空需要真的写成 NULL，
        // 而 updateById 的 NOT_NULL 策略会把 null 字段跳过，等于清不掉。
        try {
            venueMapper.update(null, Wrappers.<Venue>lambdaUpdate()
                    .eq(Venue::getId, id)
                    .set(Venue::getName, name)
                    .set(Venue::getBuilding, trimToNull(request.getBuilding()))
                    .set(Venue::getCapacity, request.getCapacity()));
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.VENUE_NAME_EXISTS);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireVenue(id);

        long unfinished = venueMapper.countUnfinishedSessions(id);
        if (unfinished > 0) {
            throw new BizException(ErrorCode.SESSION_CONFLICT,
                    "该场地有 " + unfinished + " 个未结束场次，无法删除");
        }
        venueMapper.deleteById(id);
    }

    @Override
    public VenueAvailabilityVO availability(Long id, LocalDateTime startTime, LocalDateTime endTime) {
        requireVenue(id);

        if (!startTime.isBefore(endTime)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "开始时间必须早于结束时间");
        }

        List<VenueConflictVO> conflicts = venueMapper.selectConflicts(id, startTime, endTime);
        return new VenueAvailabilityVO(conflicts.isEmpty(), conflicts);
    }

    private Venue requireVenue(Long id) {
        Venue venue = venueMapper.selectById(id);
        if (venue == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        return venue;
    }

    /**
     * 名称唯一性预检。excludeId 用于修改场景排除自己，避免「只改容量」被自己挡下。
     */
    private void ensureNameAvailable(String name, Long excludeId) {
        Long count = venueMapper.selectCount(Wrappers.<Venue>lambdaQuery()
                .eq(Venue::getName, name)
                .ne(excludeId != null, Venue::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.VENUE_NAME_EXISTS);
        }
    }

    private String trimToNull(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        return value.trim();
    }
}
