package com.campus.event.module.audit.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.common.result.PageResult;
import com.campus.event.module.audit.dto.AuditLogQuery;
import com.campus.event.module.audit.mapper.AuditLogQueryMapper;
import com.campus.event.module.audit.service.AuditQueryService;
import com.campus.event.module.audit.vo.AuditLogVO;
import org.springframework.stereotype.Service;

/**
 * 审计日志查询实现。
 *
 * <p>三个细节：
 * <ul>
 *   <li>空串条件归 null，否则页面把输入框清空后传 "" 会变成「action = ''」，查不到任何记录；</li>
 *   <li>开始时间晚于结束时间属于参数错误，直接 10001，不返回空列表让前端误以为没数据；</li>
 *   <li>分页走 PageResult.toPage，size 上限 100 在这里统一截断。</li>
 * </ul>
 */
@Service
public class AuditQueryServiceImpl implements AuditQueryService {

    private final AuditLogQueryMapper auditLogQueryMapper;

    public AuditQueryServiceImpl(AuditLogQueryMapper auditLogQueryMapper) {
        this.auditLogQueryMapper = auditLogQueryMapper;
    }

    @Override
    public PageResult<AuditLogVO> page(AuditLogQuery query) {
        normalize(query);
        IPage<AuditLogVO> page = auditLogQueryMapper.selectPage(
                PageResult.toPage(query.getPage(), query.getSize()), query);
        return PageResult.of(page);
    }

    private void normalize(AuditLogQuery query) {
        if (query.getAction() != null && query.getAction().isBlank()) {
            query.setAction(null);
        }
        if (query.getTargetType() != null && query.getTargetType().isBlank()) {
            query.setTargetType(null);
        }
        if (query.getStartTime() != null && query.getEndTime() != null
                && query.getStartTime().isAfter(query.getEndTime())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "开始时间不能晚于结束时间");
        }
    }
}
