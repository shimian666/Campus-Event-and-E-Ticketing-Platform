package com.campus.event.module.registration.dto;

import lombok.Data;

/**
 * 我的票夹查询条件（文档 9.4.3 的 GET /api/registrations/my）。
 *
 * <p>status 与 scope 都以字符串接收、在 Service 里解析：
 * scope 的取值按文档是小写 upcoming / past / all，用枚举直接绑定会让
 * {@code ?scope=upcoming} 报类型转换错，而文档给的就是小写。
 */
@Data
public class MyRegistrationQuery {

    /** REGISTERED / CHECKED_IN / CANCELLED / REFUNDED，可空表示全部 */
    private String status;

    /** upcoming（默认）/ past / all */
    private String scope;

    private int page = 1;

    private int size = 10;
}
