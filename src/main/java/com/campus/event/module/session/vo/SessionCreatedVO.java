package com.campus.event.module.session.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 创建场次的返回（文档 7.5 第 8 步）。
 *
 * <p>visible 是给前端用的提示位：活动已是 PUBLISHED 时，新场次立刻对学生可见，
 * 前端应提示「该场次已对用户可见」；草稿活动则只是保存成功。
 * 用布尔而不是让前端自己判断活动状态——活动状态可能在这两步之间被改过。
 */
@Schema(description = "创建场次返回结果")
public record SessionCreatedVO(
        @Schema(description = "场次 ID", example = "1")
        Long id,
        @Schema(description = "该场次是否已对用户可见，活动为 PUBLISHED 时为 true", example = "true")
        boolean visible) {
}
