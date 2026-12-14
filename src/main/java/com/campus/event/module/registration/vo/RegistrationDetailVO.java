package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报名详情（文档 9.4.1 第 3 条 GET /api/registrations/{id}）。
 *
 * <p>同一个对象既承担权限判定（userId 与 organizerId 决定「本人 / 组织者 / ADMIN」），
 * 也直接作为详情响应出参；这些字段本来就是持票人自己的数据，不需要额外裁剪。
 */
@Data
@Schema(description = "报名详情")
public class RegistrationDetailVO {

    @Schema(description = "报名 id", example = "1")
    private Long id;

    @Schema(description = "报名单号", example = "RG20261220000001")
    private String registrationNo;

    @Schema(description = "票码", example = "TC20261220000001")
    private String ticketCode;

    @Schema(description = "持票人用户 id", example = "1")
    private Long userId;

    @Schema(description = "活动 id", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    @Schema(description = "活动封面图片地址", example = "https://example.com/cover.jpg")
    private String coverUrl;

    @Schema(description = "活动组织者用户 id", example = "1")
    private Long organizerId;

    @Schema(description = "活动须知", example = "请提前 30 分钟入场")
    private String eventNotice;

    @Schema(description = "场次 id", example = "1")
    private Long sessionId;

    @Schema(description = "场次标题", example = "12月20日晚场")
    private String sessionTitle;

    @Schema(description = "场地名称，线上活动为空", example = "大学生活动中心")
    private String venueName;

    @Schema(description = "场次开始时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "场次结束时间", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;

    /** OPEN / CLOSED / FINISHED */
    @Schema(description = "场次状态：OPEN 开放报名 / CLOSED 已截止 / FINISHED 已结束", example = "OPEN")
    private String sessionStatus;

    @Schema(description = "票 id", example = "1")
    private Long ticketId;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    /** FREE / PAID / REALNAME */
    @Schema(description = "票种类型：FREE 免费票 / PAID 付费票 / REALNAME 实名票", example = "PAID")
    private String ticketType;

    @Schema(description = "是否可退：1 可退 / 0 不可退", example = "1")
    private Integer refundable;

    @Schema(description = "票种金额，单位元", example = "120.00")
    private BigDecimal amount;

    @Schema(description = "报名状态：REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "REGISTERED")
    private RegistrationStatus status;

    @Schema(description = "入场核验时间，未核验为空", example = "2026-12-20 19:00:00")
    private LocalDateTime checkInTime;

    @Schema(description = "取消时间，未取消为空", example = "2026-12-20 19:00:00")
    private LocalDateTime cancelledAt;

    @Schema(description = "报名创建时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;

    @Schema(description = "当前是否可取消", example = "true")
    private boolean canCancel;

    @Schema(description = "当前是否可入场核验", example = "true")
    private boolean canCheckIn;
}
