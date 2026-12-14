package com.campus.event.module.file.vo;

/**
 * 上传结果（文档 3.8 的返回体）：只回 URL、字节数、真实内容类型。
 *
 * <p>不回原始文件名与存储绝对路径：前者可能含中文或路径分隔符，后者会暴露服务器目录结构。
 * contentType 是服务端按文件头探测出来的值，不是浏览器声明的 Content-Type。
 */
public record FileVO(
        String url,
        long size,
        String contentType
) {
}
