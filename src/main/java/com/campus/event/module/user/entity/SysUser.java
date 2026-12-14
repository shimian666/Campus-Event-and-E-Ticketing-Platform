package com.campus.event.module.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.event.module.user.enums.UserRole;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * sys_user 映射，对应 schema.sql 第 28 行起的建表语句。
 *
 * <p>三个约定：
 * <ul>
 *   <li>created_at / updated_at 一律不赋值，交给数据库的 DEFAULT CURRENT_TIMESTAMP
 *       与 ON UPDATE CURRENT_TIMESTAMP，避免 Java 时钟与数据库时钟不一致；</li>
 *   <li>deleted 只声明字段，逻辑删除由 application.yaml 的
 *       global-config.db-config.logic-delete-field 统一生效，不用 @TableLogic；</li>
 *   <li>password 存的是 BCrypt 摘要，实体只在本模块的 Service 内出现，不得进入任何 VO。</li>
 * </ul>
 */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String password;

    private String realName;

    /** 学号/工号，可空；空值必须写成 null，空串会撞 uk_user_student_no */
    private String studentNo;

    private String phone;

    private String email;

    /** 落库按 name() 写 PARTICIPANT / ORGANIZER / CHECKER / ADMIN */
    private UserRole role;

    /** 1 正常 0 禁用 */
    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
