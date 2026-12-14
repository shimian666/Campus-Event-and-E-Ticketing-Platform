package com.campus.event.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 现场核验的入场时间窗，对应 application.yaml 的 {@code checkin}（文档 11.6、18.3）。
 *
 * <p>为什么不做成常量：入场窗口是现场规则，答辩演示时按需要调（比如提前 120 分钟放人），
 * 改 yaml 比改代码重新编译快。全系统只有这一个来源——M6 的 canCheckIn 标记与 M8 的扫码判定
 * 都读它，避免出现「页面显示可签到、扫码却报未到时间」的错位。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "checkin")
public class CheckinProperties {

    /** 开场前多少分钟可以开始入场，即时间窗左边界 */
    private int earlyMinutes = 60;

    /** 场次结束后还可入场多少分钟，0 表示结束后立即关闭核验 */
    private int lateMinutes = 0;
}
