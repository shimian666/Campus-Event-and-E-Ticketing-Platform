package com.campus.event.module.venue.vo;

import java.util.List;

/**
 * 时段可用性预检结果（文档 5.4.4）。
 *
 * <p>available 只是 conflicts 为空的等价表达，单独给字段是为了前端少写一次判断；
 * 两者不可能不一致，因为都在 Service 里由同一个列表得出。
 */
public record VenueAvailabilityVO(
        boolean available,
        List<VenueConflictVO> conflicts
) {
}
