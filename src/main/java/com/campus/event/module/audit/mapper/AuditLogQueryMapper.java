package com.campus.event.module.audit.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.event.module.audit.dto.AuditLogQuery;
import com.campus.event.module.audit.vo.AuditLogVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 审计日志只读 Mapper，与 {@link AuditLogMapper}（只插不改）分开放：
 * 写路径用 BaseMapper 的 insert，读路径只有下面这一条分页查询，避免两条路径互相影响。
 */
@Mapper
public interface AuditLogQueryMapper {

    /**
     * 条件分页查询，按 id 倒序（审计表自增主键，等价于按写入时间倒序）。
     *
     * <p>所有条件都用 #{} 占位，不做任何字符串拼接；分页由 MyBatis-Plus 的
     * PaginationInnerInterceptor 改写为 LIMIT，size 上限在 PageResult.toPage 里已截到 100。
     */
    IPage<AuditLogVO> selectPage(IPage<AuditLogVO> page, @Param("q") AuditLogQuery query);
}
