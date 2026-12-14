package com.campus.event.module.venue.controller;

import com.campus.event.common.result.PageResult;
import com.campus.event.common.result.Result;
import com.campus.event.config.JacksonConfig;
import com.campus.event.module.user.enums.UserRole;
import com.campus.event.module.venue.dto.VenueQuery;
import com.campus.event.module.venue.dto.VenueSaveRequest;
import com.campus.event.module.venue.service.VenueService;
import com.campus.event.module.venue.vo.VenueAvailabilityVO;
import com.campus.event.module.venue.vo.VenueVO;
import com.campus.event.security.RequireRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 场地接口，路径与文档 5.3 的接口清单一一对应。
 *
 * <p>列表与详情只要求登录（TokenInterceptor 默认规则）；维护限 ADMIN；
 * 可用性预检给组织者建场次前用，因此 ORGANIZER 与 ADMIN 都能调。
 */
@Tag(name = "M2 场地", description = "场地档案与时段可用性预检（文档第 5 章）")
@RestController
@RequestMapping("/api/venues")
public class VenueController {

    private final VenueService venueService;

    public VenueController(VenueService venueService) {
        this.venueService = venueService;
    }

    @Operation(summary = "场地分页列表",
            description = "按名称、楼栋分页查询场地档案，返回额定容量；只要求登录，供组织者建场次时选场地。")
    @GetMapping
    public Result<PageResult<VenueVO>> page(@ModelAttribute VenueQuery query) {
        return Result.ok(venueService.page(query));
    }

    @Operation(summary = "场地详情", description = "按 id 查询场地档案；已逻辑删除或不存在返回 10003。只要求登录。")
    @GetMapping("/{id}")
    public Result<VenueVO> detail(@PathVariable Long id) {
        return Result.ok(venueService.detail(id));
    }

    @Operation(summary = "新增场地（ADMIN）",
            description = "场地名唯一；成功返回新场地 id。限 ADMIN。")
    @PostMapping
    @RequireRole(UserRole.ADMIN)
    public Result<Map<String, Long>> create(@Valid @RequestBody VenueSaveRequest request) {
        return Result.ok(Map.of("id", venueService.create(request)), "创建成功");
    }

    @Operation(summary = "修改场地（ADMIN）",
            description = "修改名称、楼栋与容量；改名后与既有场地重名返回 10006。限 ADMIN。")
    @PutMapping("/{id}")
    @RequireRole(UserRole.ADMIN)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody VenueSaveRequest request) {
        venueService.update(id, request);
        return Result.ok(null, "更新成功");
    }

    @Operation(summary = "逻辑删除场地（ADMIN）",
            description = "deleted 置 1；已被场次引用的场地不允许删除，返回资源冲突。限 ADMIN。")
    @DeleteMapping("/{id}")
    @RequireRole(UserRole.ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        venueService.delete(id);
        return Result.ok(null, "删除成功");
    }

    /**
     * 时间参数按文档 3.7 的 {@code yyyy-MM-dd HH:mm:ss} 绑定；
     * 格式不对由 Spring 转换失败后归入 10001，缺参数同样是 10001。
     */
    @Operation(summary = "指定时段是否可用",
            description = "预检场地在 [startTime, endTime) 是否与既有场次冲突，返回 available 与冲突场次摘要。"
                    + "只作预检，最终判定仍在 M4 创建场次的事务里做一次。限 ORGANIZER / ADMIN。")
    @GetMapping("/{id}/availability")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<VenueAvailabilityVO> availability(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(pattern = JacksonConfig.DATE_TIME_PATTERN) LocalDateTime startTime,
            @RequestParam @DateTimeFormat(pattern = JacksonConfig.DATE_TIME_PATTERN) LocalDateTime endTime) {
        return Result.ok(venueService.availability(id, startTime, endTime));
    }
}
