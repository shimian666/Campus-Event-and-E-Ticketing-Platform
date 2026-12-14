package com.campus.event.module.registration.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 时间冲突判定结果（文档 14.5.4）。
 *
 * <p>没有任何冲突时冲突接口返回 null，工具据此返回 {@code conflict=false}；
 * 这条判定同时供 createRegistration 在生成摘要前复查一次。
 */
@Data
public class AgentConflictVO {

    private Long registrationId;

    private String eventTitle;

    private String sessionTitle;

    private LocalDateTime startTime;

    private LocalDateTime endTime;
}
