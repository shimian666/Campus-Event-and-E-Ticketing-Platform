package com.campus.event.module.file.enums;

/**
 * 上传业务类型，对应文档 3.8 的 {@code bizType} 查询参数。
 *
 * <p>目前两类文件的限制完全相同（≤5MB、JPEG/PNG/WEBP），所以类型不参与存储路径。
 * 保留这个参数的意义是接口契约：将来头像需要裁剪尺寸、封面需要更宽比例时，
 * 分流点是这里，而不是在前端偷偷用不同路径。
 */
public enum FileBizType {

    /** 活动封面 */
    EVENT_COVER,

    /** 用户头像 */
    AVATAR
}
