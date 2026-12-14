package com.campus.event.module.file.service;

import com.campus.event.module.file.vo.FileVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 通用文件上传（文档 3.8、附录 A 第 79 条）。
 */
public interface FileService {

    /**
     * 校验并保存一张图片，返回可访问的 URL。
     *
     * <p>校验三道：非空、≤5MB、按文件头判断真实类型（只认 JPEG / PNG / WEBP）。
     * 扩展名由探测结果决定，原始文件名整个丢弃——这是防路径穿越与中文乱码的根治办法。
     *
     * @throws com.campus.event.common.exception.BizException 10001 参数不合法；90001 落盘失败
     */
    FileVO upload(MultipartFile file);
}
