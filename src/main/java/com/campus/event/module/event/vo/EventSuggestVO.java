package com.campus.event.module.event.vo;

import lombok.Data;

/**
 * 搜索框联想词（文档 6.4.7 的 GET /api/events/suggest）。
 */
@Data
public class EventSuggestVO {

    private Long id;

    private String title;
}
