package com.campus.event.module.stat.vo;

import lombok.Data;

/**
 * 平台用户数（文档 13.2 的「用户数」，按角色拆开便于渲染环形图）。
 * 只统计 deleted=0 的账号。
 */
@Data
public class UserCountVO {

    private long total;

    private long participant;

    private long organizer;

    private long checker;

    private long admin;
}
