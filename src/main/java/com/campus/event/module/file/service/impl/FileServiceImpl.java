package com.campus.event.module.file.service.impl;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.config.UploadProperties;
import com.campus.event.module.file.service.FileService;
import com.campus.event.module.file.vo.FileVO;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 本地磁盘存储，落地文档 3.8 的四条约定。
 *
 * <p>三条实现取舍：
 * <ul>
 *   <li>整个文件读进内存再落盘。上限 5MB，单次上传的内存代价可接受，
 *       换来的是「校验的字节」与「落盘的字节」是同一份，不存在边读边写导致的大小与类型不一致；</li>
 *   <li>类型只认文件头，不认扩展名、不认浏览器给的 Content-Type。
 *       把 .exe 改名成 .png 传上来，文件头仍是 MZ，直接拒（TC-59）；</li>
 *   <li>文件名由服务端生成（UUID + 探测出的扩展名），原始文件名从头到尾不参与拼接，
 *       路径穿越与中文编码问题因此不存在。</li>
 * </ul>
 */
@Service
public class FileServiceImpl implements FileService {

    /** 文档 3.8：单文件 ≤ 5MB，与 application.yaml 的 multipart 上限保持一致 */
    private static final long MAX_SIZE_BYTES = 5L * 1024 * 1024;

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private final Path root;
    private final String urlPrefix;

    public FileServiceImpl(UploadProperties properties) {
        // 启动时算一次绝对路径：后续每次上传都基于它拼，避免相对路径随进程工作目录漂移
        this.root = Paths.get(properties.getDir()).toAbsolutePath().normalize();
        this.urlPrefix = properties.getUrlPrefix();
    }

    @Override
    public FileVO upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择要上传的文件");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new BizException(ErrorCode.PARAM_INVALID, "文件超过 5MB，请压缩后再试");
        }

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "读取上传文件失败，请重新上传");
        }

        ImageType type = ImageType.detect(content);

        String month = MONTH.format(LocalDate.now());
        String fileName = UUID.randomUUID().toString().replace("-", "") + type.extension;
        Path dir = root.resolve(month);

        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve(fileName), content);
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件保存失败，请稍后再试");
        }

        return new FileVO(urlPrefix + "/" + month + "/" + fileName, content.length, type.contentType);
    }

    /**
     * 允许的三种图片格式。顺序即探测顺序，互斥性由文件头签名保证。
     */
    private enum ImageType {

        JPEG("image/jpeg", ".jpg"),
        PNG("image/png", ".png"),
        WEBP("image/webp", ".webp");

        private final String contentType;
        private final String extension;

        ImageType(String contentType, String extension) {
            this.contentType = contentType;
            this.extension = extension;
        }

        /**
         * @throws BizException 10001 文件头不属于任何允许的图片格式
         */
        static ImageType detect(byte[] content) {
            // JPEG：FF D8 FF
            if (startsWith(content, 0xFF, 0xD8, 0xFF)) {
                return JPEG;
            }
            // PNG：89 50 4E 47 0D 0A 1A 0A
            if (startsWith(content, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
                return PNG;
            }
            // WEBP：RIFF....WEBP，第 4—7 字节是文件长度，必须跳过再判
            if (asciiAt(content, 0, "RIFF") && asciiAt(content, 8, "WEBP")) {
                return WEBP;
            }
            throw new BizException(ErrorCode.PARAM_INVALID, "只支持 JPEG / PNG / WEBP 图片，请确认文件类型");
        }

        private static boolean startsWith(byte[] content, int... expected) {
            if (content.length < expected.length) {
                return false;
            }
            for (int i = 0; i < expected.length; i++) {
                if ((content[i] & 0xFF) != expected[i]) {
                    return false;
                }
            }
            return true;
        }

        private static boolean asciiAt(byte[] content, int offset, String text) {
            if (content.length < offset + text.length()) {
                return false;
            }
            for (int i = 0; i < text.length(); i++) {
                if (content[offset + i] != (byte) text.charAt(i)) {
                    return false;
                }
            }
            return true;
        }
    }
}
