package com.campus.event.module.event.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.event.module.event.enums.EventCategory;
import com.campus.event.module.event.enums.EventStatus;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * event_info 映射，对应 schema.sql 第 62 行起的建表语句。
 *
 * <p>三个注意点：
 * <ul>
 *   <li>organizer_id 不接受前端传入，创建时从 JWT 取当前用户；</li>
 *   <li>venue_name 是冗余展示字段，真正的场地在场次上；发布前可由场次回填；</li>
 *   <li>status / category 按 name() 落库，与库里 VARCHAR 存的 DRAFT / LECTURE 一致。</li>
 * </ul>
 */
@Data
@TableName("event_info")
public class EventInfo {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String coverUrl;

    private EventCategory category;

    /** 逗号分隔，最多 6 个；不建关联表，校园项目量级不值得（文档 6.6） */
    private String tags;

    private Long organizerId;

    private String summary;

    private String description;

    private String notice;

    /** 主场地名称冗余副本，列表页免 JOIN */
    private String venueName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private EventStatus status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
