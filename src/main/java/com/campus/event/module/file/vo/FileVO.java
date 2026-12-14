package com.campus.event.module.file.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 上传结果（文档 3.8 的返回体）：只回 URL、字节数、真实内容类型。
 *
 * <p>不回原始文件名与存储绝对路径：前者可能含中文或路径分隔符，后者会暴露服务器目录结构。
 * contentType 是服务端按文件头探测出来的值，不是浏览器声明的 Content-Type。
 */
@Schema(description = "上传结果，只包含 URL、字节数与真实内容类型")
public record FileVO(
        @Schema(description = "可访问的文件 URL，不含服务器绝对路径")
        String url,
        @Schema(description = "文件字节数", example = "102400")
        long size,
        @Schema(description = "服务端按文件头探测的内容类型，不是浏览器声明的值", example = "image/jpeg")
        String contentType
) {
}
