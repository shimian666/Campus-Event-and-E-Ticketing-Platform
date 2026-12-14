package com.campus.event.module.event.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 活动详情里的场次（文档 6.4.2 的 sessions 元素）。
 *
 * <p>status 用 String 而不是 M4 的枚举：场次状态枚举属于场次模块，
 * 活动模块只需要原样透出 OPEN / CLOSED / FINISHED，不 import 上层模块的类型。
 */
@Data
public class EventSessionVO {

    private Long id;

    private String title;

    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer capacity;

    private Integer booked;

    /** capacity - booked，由 Service 计算，避免前端各算一遍出现负数展示 */
    private Integer remaining;

    private String status;

    private List<EventTicketTypeVO> ticketTypes;
}
