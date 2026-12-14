package com.campus.event.module.audit.service.impl;

import com.campus.event.module.audit.entity.AuditLog;
import com.campus.event.module.audit.enums.AuditAction;
import com.campus.event.module.audit.mapper.AuditLogMapper;
import com.campus.event.module.audit.service.AuditService;
import com.campus.event.security.CurrentUser;
import com.campus.event.security.LoginUser;
import org.springframework.stereotype.Service;

/**
 * 审计写入实现。
 *
 * <p>不标 @Transactional：它要么跟着调用方的事务走（REQUIRED 是默认传播），
 * 要么自成一条独立提交，两种情况都不需要在这里开事务注解。
 */
@Service
public class AuditServiceImpl implements AuditService {

    /** 与 schema 的 VARCHAR(1000) 对齐，超出就截断，不让插入报 1406 */
    private static final int DETAIL_MAX_LENGTH = 1000;

    private final AuditLogMapper auditLogMapper;

    public AuditServiceImpl(AuditLogMapper auditLogMapper) {
        this.auditLogMapper = auditLogMapper;
    }

    @Override
    public void record(AuditAction action, String targetType, Long targetId, String detail) {
        LoginUser user = CurrentUser.get();
        recordBy(user == null ? null : user.id(), action, targetType, targetId, detail);
    }

    @Override
    public void recordBy(Long operatorId, AuditAction action, String targetType, Long targetId, String detail) {
        AuditLog log = new AuditLog();
        log.setOperatorId(operatorId);
        log.setAction(action.name());
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetail(truncate(detail));
        auditLogMapper.insert(log);
    }

    private String truncate(String detail) {
        if (detail == null || detail.length() <= DETAIL_MAX_LENGTH) {
            return detail;
        }
        return detail.substring(0, DETAIL_MAX_LENGTH - 3) + "...";
    }
}
