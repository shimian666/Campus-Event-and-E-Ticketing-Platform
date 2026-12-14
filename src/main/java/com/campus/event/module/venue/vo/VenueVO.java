package com.campus.event.module.venue.vo;

import com.campus.event.module.venue.entity.Venue;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 场地出参，列表与详情共用（文档 5.4.1 的响应字段）。
 *
 * <p>刻意不带 deleted / updatedAt：前者是逻辑删除标记，后者对本模块的使用者没有意义。
 */
@Schema(description = "场地出参，列表与详情共用")
public record VenueVO(
        @Schema(description = "场地 ID", example = "1")
        Long id,
        @Schema(description = "场地名称", example = "大学生活动中心报告厅")
        String name,
        @Schema(description = "楼栋，可空", example = "大学生活动中心")
        String building,
        @Schema(description = "容量，0 表示未登记", example = "200")
        Integer capacity,
        @Schema(description = "创建时间", example = "2026-12-20 19:00:00")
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
