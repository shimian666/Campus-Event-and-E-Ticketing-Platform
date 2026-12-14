package com.campus.event.module.event.dto;

import com.campus.event.module.event.enums.EventCategory;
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
public class EventCreateRequest {

    @NotBlank(message = "活动标题不能为空")
    @Size(min = 2, max = 200, message = "活动标题长度需在 2—200 字之间")
    private String title;

    /** 可空，缺省 LECTURE */
    private EventCategory category;

    @Size(max = 512, message = "封面地址不能超过 512 个字符")
    private String coverUrl;

    @Size(max = 255, message = "标签不能超过 255 个字符")
    private String tags;

    @Size(max = 500, message = "简介不能超过 500 个字符")
    private String summary;

    @Size(max = 20000, message = "活动详情不能超过 20000 字")
    private String description;

    @Size(max = 20000, message = "参与须知不能超过 20000 字")
    private String notice;

    @Size(max = 128, message = "场地名称不能超过 128 个字符")
    private String venueName;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;
}
