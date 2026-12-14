package com.campus.event.module.event.service;

import com.campus.event.common.result.PageResult;
import com.campus.event.module.event.dto.AgentEventQuery;
import com.campus.event.module.event.dto.EventCreateRequest;
import com.campus.event.module.event.dto.EventQuery;
import com.campus.event.module.event.dto.EventUpdateRequest;
import com.campus.event.module.event.dto.OrganizerEventQuery;
import com.campus.event.module.event.vo.AgentEventDetailVO;
import com.campus.event.module.event.vo.AgentEventSearchVO;
import com.campus.event.module.event.vo.EventCreatedVO;
import com.campus.event.module.event.vo.EventDetailVO;
import com.campus.event.module.event.vo.EventListItemVO;
import com.campus.event.module.event.vo.EventSuggestVO;

import java.util.List;

/**
 * M3 活动服务：活动的生命周期（草稿 → 发布 → 结束 / 取消）+ 公开检索。
 *
 * <p>归属口径统一为「本人或 ADMIN」：所有管理类方法先按 id 查活动，
 * 不存在抛 30001，存在但不是本人且不是管理员抛 20003。
 */
public interface EventService {

    /**
     * 公开活动列表。匿名与参与者强制只看 PUBLISHED；组织者传非 PUBLISHED 时只看自己的；
     * 管理员可按 status / organizerId 任意组合查询（文档 6.4.1）。
     */
    PageResult<EventListItemVO> page(EventQuery query);

    /**
     * 活动详情（含场次、票种余量与本人的有效报名）。
     *
     * @throws com.campus.event.common.exception.BizException 30001 不存在，或草稿/已取消且非本人
     */
    EventDetailVO detail(Long id);

    /**
     * 创建草稿活动，organizerId 取当前登录用户。
     *
     * @throws com.campus.event.common.exception.BizException 30003 时间不合法、10001 参数问题
     */
    EventCreatedVO create(EventCreateRequest request);

    /**
     * 编辑活动：DRAFT 全量可改，PUBLISHED 只允许改封面/简介/详情/须知，终态拒绝。
     *
     * @throws com.campus.event.common.exception.BizException 30001 / 20003 / 30002
     */
    void update(Long id, EventUpdateRequest request);

    /**
     * 发布：五项校验（草稿态、至少一场次、每场至少一个在售票种、场次时间自洽）全过才置 PUBLISHED。
     *
     * @throws com.campus.event.common.exception.BizException 30004 校验未通过、30002 状态不允许
     */
    void publish(Long id);

    /**
     * 取消活动：状态置 CANCELLED，并级联关闭场次、回滚库存与名额、取消报名、退款、发通知。
     *
     * @throws com.campus.event.common.exception.BizException 30002 仅已发布可取消
     */
    void cancel(Long id);

    /**
     * 手动结束活动：PUBLISHED → FINISHED，同时把场次置 FINISHED。
     *
     * @throws com.campus.event.common.exception.BizException 30002 状态不允许
     */
    void finish(Long id);

    /**
     * 删除草稿活动（逻辑删除）：有场次或报名时拒绝，提示先处理。
     *
     * @throws com.campus.event.common.exception.BizException 30002 非草稿或仍有场次/报名
     */
    void delete(Long id);

    /**
     * 我发布的活动，按状态筛选分页；organizerId 永远是当前用户。
     */
    PageResult<EventListItemVO> myEvents(OrganizerEventQuery query);

    /**
     * 标题前缀联想，最多 10 条，只返回已发布活动。
     */
    List<EventSuggestVO> suggest(String keyword);

    // ---------- 以下两个方法供 M11 智能体调用（文档 14.5.1、14.5.2） ----------

    /**
     * 按关键词、分类、日期范围检索已发布活动，最多 10 条。
     *
     * <p>强制 {@code status = PUBLISHED}：本方法不经过 Controller 的身份分流，
     * 必须自己钉死口径，模型无法通过任何参数让草稿或已取消的活动出现（文档 14.5.1）。
     *
     * @throws com.campus.event.common.exception.BizException 10001 日期格式非法、范围超 90 天或分类不存在
     */
    AgentEventSearchVO searchForAgent(AgentEventQuery query);

    /**
     * 活动详情投影供模型使用：只含场次、票种余量与参与须知。
     *
     * <p>活动不存在或状态不是 PUBLISHED 时返回 {@code found=false} 而不是抛异常——
     * 工具需要把「没有找到」如实交给模型（文档 14.5.2）。
     */
    AgentEventDetailVO getDetailForAgent(Long eventId);
}
