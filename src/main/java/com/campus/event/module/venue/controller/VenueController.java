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
@RestController
@RequestMapping("/api/venues")
public class VenueController {

    private final VenueService venueService;

    public VenueController(VenueService venueService) {
        this.venueService = venueService;
    }

    @GetMapping
    public Result<PageResult<VenueVO>> page(@ModelAttribute VenueQuery query) {
        return Result.ok(venueService.page(query));
    }

    @GetMapping("/{id}")
    public Result<VenueVO> detail(@PathVariable Long id) {
        return Result.ok(venueService.detail(id));
    }

    @PostMapping
    @RequireRole(UserRole.ADMIN)
    public Result<Map<String, Long>> create(@Valid @RequestBody VenueSaveRequest request) {
        return Result.ok(Map.of("id", venueService.create(request)), "创建成功");
    }

    @PutMapping("/{id}")
    @RequireRole(UserRole.ADMIN)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody VenueSaveRequest request) {
        venueService.update(id, request);
        return Result.ok(null, "更新成功");
    }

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
    @GetMapping("/{id}/availability")
    @RequireRole({UserRole.ORGANIZER, UserRole.ADMIN})
    public Result<VenueAvailabilityVO> availability(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(pattern = JacksonConfig.DATE_TIME_PATTERN) LocalDateTime startTime,
            @RequestParam @DateTimeFormat(pattern = JacksonConfig.DATE_TIME_PATTERN) LocalDateTime endTime) {
        return Result.ok(venueService.availability(id, startTime, endTime));
    }
}
