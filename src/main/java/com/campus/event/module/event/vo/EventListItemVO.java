package com.campus.event.module.event.vo;

import com.campus.event.module.event.enums.EventCategory;
import com.campus.event.module.event.enums.EventStatus;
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
public class EventListItemVO {

    private Long id;

    private String title;

    private String coverUrl;

    private EventCategory category;

    /** 逗号分隔原样返回，列表页只做标签展示，不拆数组 */
    private String tags;

    private String summary;

    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private EventStatus status;

    private Integer sessionCount;

    /** 在售票种的最低票价；无票种时为 0.00 */
    private BigDecimal minPrice;

    /** 在售票种剩余总量，仅作展示，报名以实时扣减为准 */
    private Integer totalAvailable;
}
