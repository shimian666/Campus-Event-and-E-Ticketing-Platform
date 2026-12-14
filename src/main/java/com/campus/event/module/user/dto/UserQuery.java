package com.campus.event.module.user.dto;

import com.campus.event.module.user.enums.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 用户列表查询条件（文档 4.4.3 的 GET /api/users）。
 *
 * <p>page 与 size 的兜底在 PageResult.of 里做，这里只给默认值，
 * 不重复裁剪；size 上限 100 由分页插件与服务端两边同时挡。
 */
@Schema(description = "用户列表查询条件")
@Data
public class UserQuery {

    /** 角色过滤，可空 */
    @Schema(description = "角色过滤，可空：PARTICIPANT / ORGANIZER / CHECKER / ADMIN", example = "PARTICIPANT")
    private UserRole role;

    /** 账号或姓名关键词，可空；Service 里 trim 并限制 ≤50 */
    @Schema(description = "账号或姓名关键词，可空，最长 50 个字符")
    private String keyword;

    /** 1 正常 / 0 禁用，可空 */
    @Schema(description = "账号状态过滤，可空：1 正常 / 0 禁用", example = "1")
    private Integer status;

    @Schema(description = "页码，小于 1 时按 1 处理", example = "1")
    private int page = 1;

    @Schema(description = "每页条数，上限 100", example = "10")
    private int size = 10;

    /** 排序，格式「字段名,asc|desc」；白名单见 UserSortField，缺省 id,desc */
    @Schema(description = "排序，格式「字段名,asc|desc」，白名单见 UserSortField，缺省 id,desc", example = "id,desc")
    private String sort;
}
