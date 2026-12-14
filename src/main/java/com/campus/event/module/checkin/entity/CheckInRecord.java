package com.campus.event.module.checkin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 现场核验记录（check_in_record 表，文档 11.6）。
 * <p>
 * 两条关键约定写在这里，避免后来的人「顺手修好」：
 * <ol>
 *   <li>{@code registrationId} 允许为空，**失败记录必须为 NULL**。MySQL 唯一索引允许多个 NULL，
 *       所以同一个无效码扫一百次能留一百条；若失败记录写成「匹配到的报名 id」，
 *       第二次扫描就会撞 uk_checkin_registration，反而记不下来。</li>
 *   <li>{@code sessionId} 存的是**核验员选定的场次**，不是票自己的场次——
 *       「场次不符」这种失败记录也要能看出当时在哪个检票口扫的。</li>
 * </ol>
 * 本表没有 deleted 列（核验记录只增不改不删），因此不要加 @TableLogic。
 */
@Data
@TableName("check_in_record")
public class CheckInRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 扫到的原始票码，原样留存（伪造的码也要能查） */
    private String ticketCode;

    /** 成功记录=报名 id；失败记录=null（不占唯一键） */
    private Long registrationId;

    /** 核验员选定的场次 id */
    private Long sessionId;

    /** 执行核验的人；不加外键，账号被清理也不影响历史记录 */
    private Long checkerId;

    /** 取值见 {@link com.campus.event.module.checkin.enums.CheckinResult} */
    private String result;

    /** 给核验员看的提示文案，与 result 一一对应 */
    private String message;

    /** 如 iPad-Safari / MANUAL（手动补签） */
    private String deviceInfo;

    /** 库里有默认值 CURRENT_TIMESTAMP，插入时不赋值 */
    private LocalDateTime createdAt;
}
