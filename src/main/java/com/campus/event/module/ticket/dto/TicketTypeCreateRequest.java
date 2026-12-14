package com.campus.event.module.ticket.dto;

import com.campus.event.module.ticket.enums.TicketTypeKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 创建票种入参（文档 8.4.1 的 POST /api/sessions/{sessionId}/ticket-types）。
 *
 * <p>注解只校验格式与取值范围，跨字段与读库规则全部在 Service：
 * FREE 的价格必须为 0、同一场次内不重名、库存总量不得超过场次名额、售卖窗口先后顺序。
 */
@Data
@Schema(description = "创建票种入参")
public class TicketTypeCreateRequest {

    @NotBlank(message = "票种名称不能为空")
    @Size(max = 64, message = "票种名称最长 64 个字符")
    @Schema(description = "票种名称，同一场次内不可重名，最长 64 个字符", example = "学生票")
    private String name;

    @NotNull(message = "票种类型不能为空")
    @Schema(description = "票种类型，取值 FREE / PAID / REALNAME；FREE 的价格必须为 0", example = "PAID")
    private TicketTypeKind type;

    @NotNull(message = "票价不能为空")
    @DecimalMin(value = "0.00", message = "票价不能为负数")
    @Digits(integer = 8, fraction = 2, message = "票价格式不正确，最多两位小数")
    @Schema(description = "票价，单位元，最多两位小数", example = "120.00")
    private BigDecimal price;

    @NotNull(message = "总库存不能为空")
    @Min(value = 1, message = "总库存至少为 1")
    @Schema(description = "总库存，至少为 1，且不得超过场次名额", example = "100")
    private Integer totalStock;

    /** 可空：两个都为空表示立即开售且不设停售（文档 8.4.1） */
    @Schema(description = "开售时间，与 saleEnd 同时为空表示立即开售且不设停售", example = "2026-12-01 00:00:00")
    private LocalDateTime saleStart;

    @Schema(description = "停售时间，需晚于开售时间", example = "2026-12-20 18:00:00")
    private LocalDateTime saleEnd;

    /** 可空，默认 1（可退）；免费票也可设为不可退 */
    @Schema(description = "是否可退，1 表示可退、0 表示不可退，可空，缺省 1", example = "1")
    private Integer refundable;
}
