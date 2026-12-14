package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 取消报名的响应（POST /api/registrations/{id}/cancel，文档 9.4.6）。
 * <p>
 * releasedStock / releasedSeat 如实反映两条回补 UPDATE 是否真的影响了一行。
 * 为什么不当成「成功就都为 true」：{@code decreaseBooked} 带 {@code booked > 0} 条件、
 * {@code increaseStock} 带 {@code available_stock < total_stock} 条件，命中 0 行说明库里的
 * 计数已经和报名数对不上（人工改过库或历史脏数据）。这时取消本身成功，但要把异常暴露出来，
 * 而不是假装一切正常——现场点名对不上人数时，这两个字段是唯一的排查线索。
 */
@Data
@Schema(description = "取消报名结果")
public class CancelRegistrationVO {

    @Schema(description = "报名 id", example = "208")
    private Long id;

    @Schema(description = "取消后的状态", example = "CANCELLED")
    private String status;

    @Schema(description = "库存是否已回补（false 表示库里的库存计数与报名数已不一致）", example = "true")
    private Boolean releasedStock;

    @Schema(description = "场次名额是否已回补（false 表示 booked 已为 0 或计数异常）", example = "true")
    private Boolean releasedSeat;
}
