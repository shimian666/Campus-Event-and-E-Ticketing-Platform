package com.campus.event.module.session.vo;

/**
 * 创建场次的返回（文档 7.5 第 8 步）。
 *
 * <p>visible 是给前端用的提示位：活动已是 PUBLISHED 时，新场次立刻对学生可见，
 * 前端应提示「该场次已对用户可见」；草稿活动则只是保存成功。
 * 用布尔而不是让前端自己判断活动状态——活动状态可能在这两步之间被改过。
 */
public record SessionCreatedVO(Long id, boolean visible) {
}
