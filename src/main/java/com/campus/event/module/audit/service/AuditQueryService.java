package com.campus.event.module.audit.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.audit.dto.AuditLogQuery;
import com.campus.event.module.audit.vo.AuditLogVO;

/**
 * 审计日志查询（文档 13.4.3）。只读：不存在新增、修改、删除审计的入口。
 */
public interface AuditQueryService {

    PageResult<AuditLogVO> page(AuditLogQuery query);
}
