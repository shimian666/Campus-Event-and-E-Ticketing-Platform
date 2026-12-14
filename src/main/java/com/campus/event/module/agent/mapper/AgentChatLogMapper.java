package com.campus.event.module.agent.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.agent.entity.AgentChatLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * ai_chat_log 的读写入口。只做三件事：插入留痕、按会话取最近若干轮、按会话清空。
 */
@Mapper
public interface AgentChatLogMapper extends BaseMapper<AgentChatLog> {

    /**
     * 取某会话最近 limit 轮，返回结果按 id 升序（子查询倒序取最近，外层再翻回来）。
     */
    List<AgentChatLog> selectRecent(@Param("userId") Long userId,
                                    @Param("sessionId") String sessionId,
                                    @Param("limit") int limit);

    /** 清空某会话的上下文（文档 14.3 第 7 条），返回删除条数。 */
    int deleteBySession(@Param("userId") Long userId, @Param("sessionId") String sessionId);
}
