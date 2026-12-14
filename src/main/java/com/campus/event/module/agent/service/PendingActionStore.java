package com.campus.event.module.agent.service;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.config.AgentProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 待确认动作的存储（文档 14.6）。
 *
 * <p>文档首选 Redis（key: agent:action:{id}，TTL 300s）；本项目没有 Redis，
 * 按文档给的降级方案用 ConcurrentHashMap + 定时清理。四条约束一条不少：
 * 与用户绑定、5 分钟过期、只能执行一次（confirm 先取后删）、过期后必须重新发起。
 *
 * <p>单机内存存储的已知边界：多实例部署时动作只存在于生成它的进程，
 * 确认请求落到另一个实例会得到 80003。课程演示是单实例，可以接受；
 * 真要多实例，把本类换成 Redis 实现即可，接口不变。
 */
@Component
public class PendingActionStore {

    private static final Logger log = LoggerFactory.getLogger(PendingActionStore.class);

    private final Map<String, PendingAction> actions = new ConcurrentHashMap<>();

    private final AgentProperties properties;

    public PendingActionStore(AgentProperties properties) {
        this.properties = properties;
    }

    /**
     * 生成一个待确认动作。actionId 取 UUID 前 8 位：卡片与日志里都好读，
     * 撞键概率可以忽略，且即使撞上也只是覆盖一个未确认的动作。
     */
    public PendingAction create(Long userId, String type, Map<String, Object> params, String summary, Object detail) {
        String actionId = "act-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        LocalDateTime now = LocalDateTime.now();
        PendingAction action = new PendingAction(actionId, userId, type, params, summary, detail,
                now, now.plusSeconds(properties.getPendingTtlSeconds()));
        actions.put(actionId, action);
        return action;
    }

    /** 只读查看，供对话响应回填 pendingAction；不做归属判定。 */
    public PendingAction find(String actionId) {
        return actionId == null ? null : actions.get(actionId);
    }

    /**
     * 确认前取出并校验：存在、属于当前用户、未过期。
     * 校验通过后立刻移除，保证「只能执行一次」——执行失败也不允许重复点。
     *
     * @throws BizException 80003 不存在或已过期；20003 不属于当前用户
     */
    public PendingAction consume(String actionId, Long userId) {
        PendingAction action = actions.get(actionId);
        if (action == null) {
            throw new BizException(ErrorCode.PENDING_ACTION_EXPIRED);
        }
        if (!action.getUserId().equals(userId)) {
            // 不透露「这个 id 存在但不属于你」，一律按越权处理
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (LocalDateTime.now().isAfter(action.getExpireAt())) {
            actions.remove(actionId);
            throw new BizException(ErrorCode.PENDING_ACTION_EXPIRED);
        }
        actions.remove(actionId);
        return action;
    }

    /**
     * 放弃动作：不写任何业务数据（文档 14.6）。
     *
     * @throws BizException 80003 不存在或已过期；20003 不属于当前用户
     */
    public void discard(String actionId, Long userId) {
        PendingAction action = actions.get(actionId);
        if (action == null) {
            throw new BizException(ErrorCode.PENDING_ACTION_EXPIRED);
        }
        if (!action.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        actions.remove(actionId);
    }

    /** 兜底清理：确认与放弃都会删，这里只是防止用户既不点确认也不点放弃留下垃圾。 */
    @Scheduled(fixedDelay = 60_000L)
    public void purgeExpired() {
        LocalDateTime now = LocalDateTime.now();
        int before = actions.size();
        actions.entrySet().removeIf(entry -> now.isAfter(entry.getValue().getExpireAt()));
        int removed = before - actions.size();
        if (removed > 0) {
            log.debug("清理过期待确认动作 {} 个，剩余 {} 个", removed, actions.size());
        }
    }
}
