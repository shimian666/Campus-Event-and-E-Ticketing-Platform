package com.campus.event.module.event.vo;

import com.campus.event.module.event.enums.EventCategory;
import com.campus.event.module.event.enums.EventStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 活动列表项（文档 6.4.1 的 records 元素）。
 *
 * <p>不返回 description / notice：TEXT 字段在列表页是纯浪费；
 * 场次数、最低票价、剩余总量由同一条聚合 SQL 算出，避免前端再发 N 次请求。
 */
@Data
@Schema(description = "活动列表项")
public class EventListItemVO {

    @Schema(description = "活动 ID", example = "1")
    private Long id;

    @Schema(description = "活动标题", example = "校园人工智能讲座")
    private String title;

    @Schema(description = "封面图片地址", example = "/uploads/cover/ai-lecture.jpg")
    private String coverUrl;

    @Schema(description = "活动分类，取值 LECTURE / CONTEST / SHOW / CLUB", example = "LECTURE")
    private EventCategory category;

    /** 逗号分隔原样返回，列表页只做标签展示，不拆数组 */
    @Schema(description = "标签，逗号分隔原样返回", example = "科技,讲座")
    private String tags;

    @Schema(description = "活动简介", example = "邀请业界专家分享大模型在校园场景的落地实践")
    private String summary;

    @Schema(description = "场地名称", example = "图书馆报告厅")
    private String venueName;

    @Schema(description = "活动开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "活动结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "活动状态，取值 DRAFT / PUBLISHED / FINISHED / CANCELLED", example = "PUBLISHED")
    private EventStatus status;

    @Schema(description = "场次数量", example = "2")
    private Integer sessionCount;

    /** 在售票种的最低票价；无票种时为 0.00 */
    @Schema(description = "在售票种的最低票价，无票种时为 0.00", example = "120.00")
    private BigDecimal minPrice;

    /** 在售票种剩余总量，仅作展示，报名以实时扣减为准 */
    @Schema(description = "在售票种剩余总量，仅作展示，报名以实时扣减为准", example = "100")
    private Integer totalAvailable;
}
