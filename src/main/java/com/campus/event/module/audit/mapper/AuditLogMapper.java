package com.campus.event.module.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.audit.entity.AuditLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 审计日志 Mapper：只提供插入，查询在 M10 的 stat 模块里另写只读 Mapper。
 */
@Mapper
public interface AuditLogMapper extends BaseMapper<AuditLog> {
}
