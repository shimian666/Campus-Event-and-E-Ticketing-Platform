package com.campus.event.module.venue.vo;

import com.campus.event.module.venue.entity.Venue;

import java.time.LocalDateTime;

/**
 * 场地出参，列表与详情共用（文档 5.4.1 的响应字段）。
 *
 * <p>刻意不带 deleted / updatedAt：前者是逻辑删除标记，后者对本模块的使用者没有意义。
 */
public record VenueVO(
        Long id,
        String name,
        String building,
        Integer capacity,
        LocalDateTime createdAt
) {

    public static VenueVO of(Venue venue) {
        return new VenueVO(
                venue.getId(),
                venue.getName(),
                venue.getBuilding(),
                venue.getCapacity(),
                venue.getCreatedAt()
        );
    }
}
