package com.campus.event.module.registration.support;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

/**
 * 电子票二维码生成（文档 9.4.5）。
 * <p>
 * 三条硬要求：
 * <ol>
 *   <li>内容是**纯 ticket_code 字符串**，不拼 URL、不拼 JSON——扫码端少一次解析就少一类失败；</li>
 *   <li>尺寸 300×300、纠错级别 M（被手指挡住一角仍可识别）；</li>
 *   <li>必须留静区（quiet zone）：二维码四周没有白边，很多扫码器直接识别不出来。</li>
 * </ol>
 * 只依赖 zxing core：PNG 用 {@link ImageIO} 自己写，省掉 javase 的 MatrixToImageWriter 传递依赖。
 */
public final class TicketQrCode {

    /** 文档 9.4.5：300×300 */
    private static final int SIZE = 300;
    /** 静区宽度（模块数），4 是标准值，2 在屏幕上略省地方但仍可识别 */
    private static final int QUIET_ZONE = 2;
    private static final int BLACK = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;

    private TicketQrCode() {
    }

    /**
     * @param content 票码（ticket_code）
     * @return PNG 字节流；生成失败直接抛 IllegalStateException（属系统异常 → 90001）
     */
    public static byte[] png(String content) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("二维码内容不能为空");
        }
        Map<EncodeHintType, Object> hints = Map.of(
                EncodeHintType.CHARACTER_SET, "UTF-8",
                EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN, QUIET_ZONE);
        try {
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, SIZE, SIZE, hints);
            BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(),
                    BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < matrix.getHeight(); y++) {
                for (int x = 0; x < matrix.getWidth(); x++) {
                    image.setRGB(x, y, matrix.get(x, y) ? BLACK : WHITE);
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream(8 * 1024);
            ImageIO.write(image, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("二维码生成失败", e);
        }
    }
}
