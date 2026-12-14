package com.campus.event.module.venue.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 时段可用性预检结果（文档 5.4.4）。
 *
 * <p>available 只是 conflicts 为空的等价表达，单独给字段是为了前端少写一次判断；
 * 两者不可能不一致，因为都在 Service 里由同一个列表得出。
 */
@Schema(description = "时段可用性预检结果")
public record VenueAvailabilityVO(
        @Schema(description = "该时段是否可用，等价于 conflicts 为空", example = "true")
        boolean available,
        @Schema(description = "冲突场次列表，空列表表示无冲突")
        List<VenueConflictVO> conflicts
) {
}
