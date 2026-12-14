package com.campus.event.module.registration.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * getMyRegistrations 的返回体（文档 14.5.4）。
 * count 是本次返回条数，模型用它回答「我报了几场」。
 */
@Data
@Schema(description = "智能体的我的报名返回体")
public class AgentMyRegistrationVO {

    @Schema(description = "本次返回的报名条数", example = "3")
    private int count;

    @Schema(description = "我的报名条目列表")
    private List<AgentRegistrationVO> items;
}
