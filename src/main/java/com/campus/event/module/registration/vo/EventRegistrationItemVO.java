package com.campus.event.module.registration.vo;

import com.campus.event.module.registration.enums.RegistrationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动报名名单里的一条（文档 9.4.7）。
 *
 * <p>realName 对组织者下发全名——现场对名单必须用全名；学号与手机号一律脱敏，
 * 名单页不需要完整联系方式，泄露成本却很高（文档 19.1 S11）。
 */
@Data
@Schema(description = "活动报名名单条目")
public class EventRegistrationItemVO {

    @Schema(description = "报名 id", example = "1")
    private Long id;

    @Schema(description = "报名单号", example = "RG20261220000001")
    private String registrationNo;

    @Schema(description = "票码", example = "TC20261220000001")
    private String ticketCode;

    @Schema(description = "报名人用户 id", example = "1")
    private Long userId;

    @Schema(description = "报名人真实姓名，对组织者下发全名", example = "张三")
    private String realName;

    /** 2023****34，由 Service 脱敏 */
    @Schema(description = "脱敏后的学号", example = "2023****34")
    private String studentNo;

    /** 138****1234，由 Service 脱敏 */
    @Schema(description = "脱敏后的手机号", example = "138****1234")
    private String phone;

    @Schema(description = "票种名称", example = "普通票")
    private String ticketTypeName;

    @Schema(description = "报名状态：REGISTERED / CHECKED_IN / CANCELLED / REFUNDED", example = "REGISTERED")
    private RegistrationStatus status;

    @Schema(description = "入场核验时间，未核验为空", example = "2026-12-20 19:00:00")
    private LocalDateTime checkInTime;

    @Schema(description = "报名创建时间", example = "2026-12-20 19:00:00")
    private LocalDateTime createdAt;
}
