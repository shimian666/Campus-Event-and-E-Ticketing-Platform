package com.campus.event.module.session.service;

import com.campus.event.module.session.dto.SessionCreateRequest;
import com.campus.event.module.session.dto.SessionStatusRequest;
import com.campus.event.module.session.dto.SessionUpdateRequest;
import com.campus.event.module.session.vo.SessionAvailabilityVO;
import com.campus.event.module.session.vo.SessionCreatedVO;
import com.campus.event.module.session.vo.SessionVO;

import java.util.List;

/**
 * 场次服务，对应需求文档第 7 章 M4。
 *
 * <p>契约（M5、M6、M8 会直接调用，签名不要随意改）：
 * <ul>
 *   <li>所有「场次是否可报名」的判定以本模块的状态与时间为准，调用方不自己查表；</li>
 *   <li>本模块不扣名额：booked 只读，扣减由 M6 用条件更新完成（文档 7.6）；</li>
 *   <li>对外方法只收 DTO / 返回 VO，不把 EventSession 实体透出给其他模块。</li>
 * </ul>
 */
public interface SessionService {

    /**
     * 某活动的场次列表（文档 7.3 第 26 条）。
     * 普通用户只看到 OPEN 场次，与活动详情的口径一致；组织者本人与管理员看到全部。
     */
    List<SessionVO> listByEvent(Long eventId);

    /** 场次详情（文档 7.3 第 27 条），匿名可读，未发布活动的场次对外返回 30005。 */
    SessionVO detail(Long id);

    /**
     * 创建场次（文档 7.4.1）。校验顺序：活动归属与状态 → 时间 → 场地与容量 → 场地冲突，
     * 全部通过才插入。
     *
     * @return 新建场次 id，以及该场次是否已对学生可见（活动已发布时为 true）
     */
    SessionCreatedVO create(Long eventId, SessionCreateRequest request);

    /**
     * 修改场次（文档 7.4.3）。有人报名后禁止改时间与场地；容量不得小于已报名数与已分配票量。
     */
    void update(Long id, SessionUpdateRequest request);

    /** 逻辑删除场次（文档 7.2）。有人报名、或已发布活动的最后一个场次，都拒绝。 */
    void delete(Long id);

    /** 开放 / 关闭场次（文档 7.4.4）。只影响新报名，已报名的人仍可入场。 */
    void changeStatus(Long id, SessionStatusRequest request);

    /** 场次实时余量（文档 7.2），含各票种余量；要求登录。 */
    SessionAvailabilityVO availability(Long id);
}
