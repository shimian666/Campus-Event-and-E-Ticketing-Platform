package com.campus.event.module.registration.vo;

import lombok.Data;

import java.util.List;

/**
 * getMyRegistrations 的返回体（文档 14.5.4）。
 * count 是本次返回条数，模型用它回答「我报了几场」。
 */
@Data
public class AgentMyRegistrationVO {

    private int count;

    private List<AgentRegistrationVO> items;
}
