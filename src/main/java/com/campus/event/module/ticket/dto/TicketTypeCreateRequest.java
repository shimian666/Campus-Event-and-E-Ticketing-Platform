package com.campus.event.module.ticket.dto;

import com.campus.event.module.ticket.enums.TicketTypeKind;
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
public class TicketTypeCreateRequest {

    @NotBlank(message = "票种名称不能为空")
    @Size(max = 64, message = "票种名称最长 64 个字符")
    private String name;

    @NotNull(message = "票种类型不能为空")
    private TicketTypeKind type;

    @NotNull(message = "票价不能为空")
    @DecimalMin(value = "0.00", message = "票价不能为负数")
    @Digits(integer = 8, fraction = 2, message = "票价格式不正确，最多两位小数")
    private BigDecimal price;

    @NotNull(message = "总库存不能为空")
    @Min(value = 1, message = "总库存至少为 1")
    private Integer totalStock;

    /** 可空：两个都为空表示立即开售且不设停售（文档 8.4.1） */
    private LocalDateTime saleStart;

    private LocalDateTime saleEnd;

    /** 可空，默认 1（可退）；免费票也可设为不可退 */
    private Integer refundable;
}
