package com.campus.event.module.ticket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.ticket.entity.TicketType;
import com.campus.event.module.ticket.enums.TicketStatus;
import com.campus.event.module.ticket.vo.SessionContextVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * ticket_type 的读写入口。
 *
 * <p>常规读取（列表、详情）走 BaseMapper，逻辑删除由全局配置附加 deleted = 0。
 * 下面四条库存语句是文档 8.4.2 规定的固定写法，任何代码不得改成「先 SELECT 再 SET」：
 * <ul>
 *   <li>{@link #decreaseStock}：扣减，影响 0 行即售罄；</li>
 *   <li>{@link #increaseStock}：回补，WHERE 带 available_stock &lt; total_stock，
 *       防止重复回滚把余票刷到超过总库存；</li>
 *   <li>{@link #adjustStock}：运营调库存，加量与减量都不得越过 0；</li>
 *   <li>{@link #syncSoldOutStatus}：按余量维护 ON_SALE / SOLD_OUT，下架状态不动。</li>
 * </ul>
 */
@Mapper
public interface TicketTypeMapper extends BaseMapper<TicketType> {

    /**
     * 场次上下文（含活动归属与容量），票种维护的一切校验都以它为前提。
     * 场次或活动已逻辑删除时返回 null。
     */
    SessionContextVO selectSessionContext(@Param("sessionId") Long sessionId);

    /**
     * 场次下已分配票量之和（含已下架），容量校验用；excludeId 用于修改票种时排除自己。
     */
    int sumTotalStock(@Param("sessionId") Long sessionId, @Param("excludeId") Long excludeId);

    /** 扣 1 张，影响 0 行说明已售罄。 */
    int decreaseStock(@Param("id") Long id);

    /** 回补 1 张，余票已等于总库存时影响 0 行。 */
    int increaseStock(@Param("id") Long id);

    /** 一次加减 N 张：total 与 available 同步变化，两者都不得被减成负数。 */
    int adjustStock(@Param("id") Long id, @Param("delta") int delta);

    /** 余量归零置 SOLD_OUT，再次有余量时从 SOLD_OUT 恢复 ON_SALE；OFFLINE 不动。 */
    int syncSoldOutStatus(@Param("id") Long id);

    /** 上架 / 下架。 */
    int updateStatus(@Param("id") Long id, @Param("status") TicketStatus status);
}
