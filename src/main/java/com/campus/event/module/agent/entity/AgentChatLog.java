package com.campus.event.module.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 智能体会话留痕（文档 14.9），对应 ai_chat_log 表：一行一轮对话。
 *
 * <p>表里没有 deleted 列，也不参与逻辑删除：留痕只增不改，
 * 唯一的清理入口是用户主动 reset（按 session 删除）。
 */
@Data
@TableName("ai_chat_log")
public class AgentChatLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** 前端生成的会话标识，同一会话复用 */
    private String sessionId;

    /** 用户原文，脱敏后落库 */
    private String question;

    /** 模型最终回答，脱敏后落库 */
    private String answer;

    /** 「工具名(参数摘要)=状态」逗号分隔串，上限 1000 字符 */
    private String toolCalls;

    /** 本轮总耗时（毫秒） */
    private Integer latencyMs;

    /** 由数据库默认值填充，插入时不传 */
    private LocalDateTime createdAt;
}
