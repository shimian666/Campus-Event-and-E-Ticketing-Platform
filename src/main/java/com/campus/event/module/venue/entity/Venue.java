package com.campus.event.module.venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * venue 映射，对应 schema.sql 第 49 行起的建表语句。
 *
 * <p>场地只描述「有哪些地方、各能装多少人」，不描述占用关系：
 * 哪段时间被哪个场次占用由 event_session 的 venue_id + start_time + end_time 表达（文档 5.1）。
 *
 * <p>created_at / updated_at 不赋值，交给数据库默认值；deleted 只声明字段，
 * 逻辑删除由 application.yaml 的 logic-delete-field 统一接管。
 */
@Data
@TableName("venue")
public class Venue {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 唯一，靠 uk_venue_name 兜底；同一场地录成两条会让 M4 的冲突检测失效 */
    private String name;

    /** 所在楼栋，可空；列表按它精确筛选 */
    private String building;

    /** 额定容量，仅作参考；真正的名额上限是 event_session.capacity */
    private Integer capacity;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
