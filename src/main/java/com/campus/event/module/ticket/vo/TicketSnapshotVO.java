package com.campus.event.module.ticket.vo;

import com.campus.event.module.ticket.enums.TicketTypeKind;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * 票种快照，供 M6 报名、M7 下单在「校验通过后」拿到票面事实。
 *
 * <p>为什么不直接把 TicketType 实体交出去：文档 2.4.4 规定 Entity 不出 Service，
 * 而 M6/M7 需要的是 type（决定走哪条链路）、price（算订单金额）、refundable（退票校验）
 * 与 eventId（写报名冗余列），这四项正好是快照的全部字段。
 *
 * <p>不可变：调用方拿到后不应也不需要回写库存，库存只能走 decreaseStock / increaseStock。
 */
@Schema(description = "票种快照，供报名与下单使用")
public record TicketSnapshotVO(
        @Schema(description = "票种 ID", example = "1")
        Long id,
        @Schema(description = "所属活动 ID，用于写报名冗余列", example = "1")
        Long eventId,
        @Schema(description = "所属场次 ID", example = "1")
        Long sessionId,
        @Schema(description = "票种名称", example = "学生票")
        String name,
        @Schema(description = "票种类型，决定报名链路：FREE / PAID / REALNAME", example = "PAID")
        TicketTypeKind type,
        @Schema(description = "票价，用于计算订单金额", example = "120.00")
        BigDecimal price,
        @Schema(description = "是否可退，用于退票校验", example = "true")
        boolean refundable,
        @Schema(description = "当前可售余量", example = "100")
        int availableStock) {
}
