package com.campus.event.module.audit.service;

import com.campus.event.module.audit.enums.AuditAction;

/**
 * 审计写入的唯一入口，供 M1、M3、M5、M7、M10 调用。
 *
 * <p>契约（跨模块共享，签名不要改）：
 * <ul>
 *   <li>传播行为必须是 REQUIRED，跟调用方同一个事务：业务回滚时审计一起回滚，
 *       不会留下「操作没成功但日志说成功」的记录；</li>
 *   <li>detail 是 JSON 字符串，调用方自己拼，最长 1000 字符，超出截断；</li>
 *   <li>操作人从 CurrentUser 取，不接收 operatorId 参数，避免前端伪造；</li>
 *   <li>写审计失败不吞异常 —— 它和业务同生共死，吞掉就失去了追溯意义。</li>
 * </ul>
 */
public interface AuditService {

    /**
     * 记录一条审计，操作人取当前登录用户。
     *
     * @param action     动作标识
     * @param targetType 目标类型，如 EVENT / ORDER / TICKET_TYPE / USER，可空
     * @param targetId   目标主键，可空
     * @param detail     JSON 字符串，可空
     */
    void record(AuditAction action, String targetType, Long targetId, String detail);

    /**
     * 记录一条系统审计（定时任务、回调等无登录上下文的场景），操作人显式传入。
     */
    void recordBy(Long operatorId, AuditAction action, String targetType, Long targetId, String detail);
}
