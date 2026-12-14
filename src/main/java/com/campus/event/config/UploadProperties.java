package com.campus.event.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 上传目录与对外访问前缀，对应 application.yaml 的 {@code app.upload}。
 *
 * <p>为什么不做成常量：落盘目录是部署环境相关的，本机开发放在项目下的 data/upload，
 * 服务器上要挂到独立数据盘（文档 3.8 写的 /data/upload），必须能用环境变量覆盖。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.upload")
public class UploadProperties {

    /** 图片落盘根目录，实际文件在 {dir}/{yyyyMM}/{uuid}.{ext} */
    private String dir = "./data/upload";

    /** 对外访问前缀，由 WebMvcConfig 映射到 dir，与 FileService 拼出的 URL 前缀一致 */
    private String urlPrefix = "/static";
}
