package com.campus.event.module.venue.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 新增与修改场地的入参（文档 5.4.2 的 POST /api/venues、接口清单第 4 条的 PUT）。
 *
 * <p>两个动作的字段完全相同，PUT 按文档 3.1 的语义做全量更新：
 * building 传空串等价于清空楼栋，由 Service 归一化成 null。
 *
 * <p>capacity 允许为 0（表示未登记），但创建场次时必须重新确认名额（文档 5.4.2）。
 */
@Schema(description = "新增与修改场地入参，PUT 为全量更新")
@Data
public class VenueSaveRequest {

    @NotBlank(message = "场地名称不能为空")
    @Size(max = 128, message = "场地名称最长 128 个字符")
    @Schema(description = "场地名称，最长 128 个字符", example = "大学生活动中心报告厅")
    private String name;

    @Size(max = 128, message = "楼栋最长 128 个字符")
    @Schema(description = "楼栋，最长 128 个字符，传空串等价于清空", example = "大学生活动中心")
    private String building;

    @NotNull(message = "容量不能为空")
    @Min(value = 0, message = "容量不能为负数")
    @Schema(description = "容量，允许为 0 表示未登记，不能为负数", example = "200")
    private Integer capacity;
}
