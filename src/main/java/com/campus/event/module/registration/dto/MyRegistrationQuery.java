package com.campus.event.module.registration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 我的票夹查询条件（文档 9.4.3 的 GET /api/registrations/my）。
 *
 * <p>status 与 scope 都以字符串接收、在 Service 里解析：
 * scope 的取值按文档是小写 upcoming / past / all，用枚举直接绑定会让
 * {@code ?scope=upcoming} 报类型转换错，而文档给的就是小写。
 */
@Data
@Schema(description = "我的票夹查询条件")
public class MyRegistrationQuery {

    /** REGISTERED / CHECKED_IN / CANCELLED / REFUNDED，可空表示全部 */
    @Schema(description = "报名状态：REGISTERED / CHECKED_IN / CANCELLED / REFUNDED，为空表示全部", example = "REGISTERED")
    private String status;

    /** upcoming（默认）/ past / all */
    @Schema(description = "票夹范围：upcoming 即将开始 / past 已结束 / all 全部", example = "upcoming")
    private String scope;

    @Schema(description = "页码，从 1 开始", example = "1")
    private int page = 1;

    @Schema(description = "每页条数", example = "10")
    private int size = 10;
}
