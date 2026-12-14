package com.campus.event.module.file.controller;

import com.campus.event.common.result.Result;
import com.campus.event.module.file.enums.FileBizType;
import com.campus.event.module.file.service.FileService;
import com.campus.event.module.file.vo.FileVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 通用文件上传，附录 A 第 79 条。
 *
 * <p>放在 module/file 而不是 common：它是个对外接口，有 Controller 与 Service，
 * 按文档 2.4.1 的分层规则不属于「只放工具与枚举」的公共层。
 *
 * <p>鉴权走 TokenInterceptor 的默认规则——不在匿名白名单里，就必须登录。
 * 上传本身不区分角色：组织者传封面、参与者传头像。
 */
@Tag(name = "通用 文件", description = "图片上传（文档 3.8）")
@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    /**
     * @param bizType 只做取值白名单校验（EVENT_COVER / AVATAR）。用枚举接收，
     *                传错值由 Spring 转换失败后归入 10001，不需要手写 if 判断。
     *                当前两类文件的校验与存储规则相同，所以不参与路径拼接（文档 3.8）。
     */
    @Operation(summary = "上传图片",
            description = "multipart/form-data：file 为图片（jpg/png/webp，单文件 ≤5MB、整请求 ≤10MB），"
                    + "bizType 取值 EVENT_COVER / AVATAR。返回可访问的 URL，数据库只存 URL。只要求登录。")
    @PostMapping("/upload")
    public Result<FileVO> upload(@RequestParam("file") MultipartFile file,
                                 @RequestParam("bizType") FileBizType bizType) {
        return Result.ok(fileService.upload(file), "上传成功");
    }
}
