package com.campus.event.module.event.dto;

import com.campus.event.module.event.enums.EventCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 创建活动入参（文档 6.4.3）。
 *
 * <p>organizer_id / status 刻意不定义：前者由 JWT 取，后者永远是 DRAFT，
 * 从入参层面堵掉「指定归属者」与「直接建成已发布」。
 *
 * <p>时间的三条规则（早于 endTime、晚于当前、间隔 ≤30 天）要读库与比较时钟，
 * 放在 Service 里做，注解只管非空。
 */
@Data
@Schema(description = "创建活动入参")
public class EventCreateRequest {

    @NotBlank(message = "活动标题不能为空")
    @Size(min = 2, max = 200, message = "活动标题长度需在 2—200 字之间")
    @Schema(description = "活动标题，2—200 字", example = "校园人工智能讲座")
    private String title;

    /** 可空，缺省 LECTURE */
    @Schema(description = "活动分类，可空，缺省 LECTURE", example = "LECTURE")
    private EventCategory category;

    @Size(max = 512, message = "封面地址不能超过 512 个字符")
    @Schema(description = "封面图片地址，最长 512 个字符", example = "/uploads/cover/ai-lecture.jpg")
    private String coverUrl;

    @Size(max = 255, message = "标签不能超过 255 个字符")
    @Schema(description = "标签，逗号分隔，最长 255 个字符", example = "科技,讲座")
    private String tags;

    @Size(max = 500, message = "简介不能超过 500 个字符")
    @Schema(description = "活动简介，最长 500 个字符", example = "邀请业界专家分享大模型在校园场景的落地实践")
    private String summary;

    @Size(max = 20000, message = "活动详情不能超过 20000 字")
    @Schema(description = "活动详情正文，最长 20000 字", example = "面向全校学生的专题讲座，含现场答疑与实操演示。")
    private String description;

    @Size(max = 20000, message = "参与须知不能超过 20000 字")
    @Schema(description = "参与须知，最长 20000 字", example = "请提前 15 分钟入场，凭学生证签到。")
    private String notice;

    @Size(max = 128, message = "场地名称不能超过 128 个字符")
    @Schema(description = "场地名称，最长 128 个字符", example = "图书馆报告厅")
    private String venueName;

    @NotNull(message = "开始时间不能为空")
    @Schema(description = "活动开始时间，需早于结束时间且晚于当前时间", example = "2026-12-20 19:00:00")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    @Schema(description = "活动结束时间，与开始时间间隔不超过 30 天", example = "2026-12-20 21:00:00")
    private LocalDateTime endTime;
}
