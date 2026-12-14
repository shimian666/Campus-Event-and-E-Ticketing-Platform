package com.campus.event.module.event.vo;

import lombok.Data;

import java.util.List;

/**
 * getEventDetails 的返回体（文档 14.5.2）。
 *
 * <p>found=false 是正常返回而不是异常：活动不存在或未发布时，
 * 由工具把 { found:false, reason } 交给模型，要求它据实回答「没有找到」。
 */
@Data
public class AgentEventDetailVO {

    private boolean found;

    private String reason;

    private Long eventId;

    private String title;

    private String category;

    private String venueName;

    private String summary;

    /** 参与须知，模型回答「几点入场」「能不能退」时引用这一条 */
    private String notice;

    private String status;

    private List<AgentEventDetailSessionVO> sessions;
}
