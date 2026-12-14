package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 一张票的核验记录（文档 9.4.7 第 8 条）。
 *
 * <p>M8 落地前这条查询只会返回空列表，但接口与字段先按最终形态定好：
 * 前端票面页的「入场记录」区域不需要等 M8 再改一次。
 */
@Data
@Schema(description = "一张票的核验记录")
public class CheckinRecordVO {

    @Schema(description = "核验记录 id", example = "1")
    private Long id;

    @Schema(description = "票码", example = "TC20261220000001")
    private String ticketCode;

    /** SUCCESS / DUPLICATE / INVALID / EXPIRED / WRONG_SESSION */
    @Schema(description = "核验结果：SUCCESS / DUPLICATE / INVALID / EXPIRED / WRONG_SESSION", example = "SUCCESS")
    private String result;

    @Schema(description = "核验结果说明文案", example = "核验成功")
    private String message;

    @Schema(description = "核验设备信息", example = "扫码枪-A1")
    private String deviceInfo;

    /** 核验人姓名，取自 sys_user.real_name */
    @Schema(description = "核验人姓名", example = "李四")
    private String checkerName;

    @Schema(description = "核验时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;
}
