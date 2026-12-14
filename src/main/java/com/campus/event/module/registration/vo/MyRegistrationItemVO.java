package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 我的票夹里的一条（文档 9.4.3 的响应示例）。
 *
 * <p>canCancel / canCheckIn 由服务端算好下发，前端不做状态推导——
 * 规则只存在 Service 一处，改规则时前端不会漏改（文档 9.7）。
 */
@Data
@Schema(description = "我的票夹条目")
public class MyRegistrationItemVO {

    @Schema(description = "报名 id", example = "1")
    private Long id;

    @Schema(description = "报名单号", example = "RG20261220000001")
    private String registrationNo;

    @Schema(description = "活动 id", example = "1")
    private Long eventId;

    @Schema(description = "活动标题", example = "校园歌手大赛决赛")
    private String eventTitle;

    @Schema(description = "活动封面图片地址", example = "https://example.com/cover.jpg")
    private String coverUrl;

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

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "票种金额，单位元", example = "120.00")
    private BigDecimal amount;

    @Schema(description = "报名状态：REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "REGISTERED")
    private RegistrationStatus status;

    @Schema(description = "入场核验时间，未核验为空", example = "2026-12-20 19:00:00")
    private LocalDateTime checkInTime;

    @Schema(description = "报名创建时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;

    /** 不可取消时为 false，原因不在这里解释，取消接口会返回具体文案 */
    @Schema(description = "当前是否可取消", example = "true")
    private boolean canCancel;

    /** 只有未签到且落在入场时间窗内才为 true */
    @Schema(description = "当前是否可入场核验", example = "true")
    private boolean canCheckIn;
}
