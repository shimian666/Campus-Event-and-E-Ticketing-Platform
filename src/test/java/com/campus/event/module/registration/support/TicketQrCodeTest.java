package com.campus.event.module.registration.support;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 二维码生成器的**闭环**测试：生成 PNG → 再解码 → 内容必须等于票码。
 * <p>
 * 只断言「返回了 PNG 字节」是不够的：白图、空图、内容被截断的图都符合这个断言。
 * 解码回来才能证明「二维码内容就是 ticket_code」这条文档要求真的成立
 * （文档 9.4.2：二维码内容 = 纯 ticket_code，不拼 URL、不拼 JSON）。
 * <p>
 * 解码用 zxing core 自带的 MultiFormatReader；core 里没有 BufferedImage 的
 * LuminanceSource（那个在 javase 包里），所以这里手写一个 20 行的实现，
 * 避免为了测试再引一个依赖。
 */
class TicketQrCodeTest {

    @Test
    @DisplayName("生成 → 解码：内容等于票码，尺寸 300×300")
    void encodeThenDecode() throws Exception {
        String code = "EVT7K3M9Q2XB5N8";

        byte[] png = TicketQrCode.png(code);
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));

        assertEquals(300, image.getWidth(), "文档 9.4.5 要求 300×300");
        assertEquals(300, image.getHeight());

        LuminanceSource source = new RgbLuminanceSource(image);
        Result result = new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(source)));

        assertEquals(code, result.getText(), "二维码内容必须就是 ticket_code 本身");
    }

    @Test
    @DisplayName("长票码也能编码解码（64 位上限内的极端情况）")
    void encodeLongCode() throws Exception {
        String code = "EVT" + "A".repeat(29);   // 32 字符，远超真实票码的 15 位
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(TicketQrCode.png(code)));
        Result result = new MultiFormatReader()
                .decode(new BinaryBitmap(new HybridBinarizer(new RgbLuminanceSource(image))));
        assertEquals(code, result.getText());
    }

    @Test
    @DisplayName("空内容直接拒绝，不生成一张扫不出东西的白图")
    void blankContentRejected() {
        assertThrows(IllegalArgumentException.class, () -> TicketQrCode.png("  "));
        assertThrows(IllegalArgumentException.class, () -> TicketQrCode.png(null));
    }

    @Test
    @DisplayName("输出的是合法 PNG 头（89 50 4E 47）")
    void pngSignature() {
        byte[] png = TicketQrCode.png("EVT7K3M9Q2XB5N8");
        assertTrue(png.length > 500, "过小说明没画出模块");
        assertArrayEquals(new byte[]{(byte) 0x89, 'P', 'N', 'G'}, new byte[]{png[0], png[1], png[2], png[3]});
    }

    /** 把 BufferedImage 转成 zxing 需要的灰度矩阵（core 包里没有现成实现） */
    private static final class RgbLuminanceSource extends LuminanceSource {

        private final byte[] luminances;

        private RgbLuminanceSource(BufferedImage image) {
            super(image.getWidth(), image.getHeight());
            int width = image.getWidth();
            int height = image.getHeight();
            this.luminances = new byte[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int rgb = image.getRGB(x, y);
                    int r = (rgb >> 16) & 0xFF;
                    int g = (rgb >> 8) & 0xFF;
                    int b = rgb & 0xFF;
                    // 亮度公式与 ImageIO 的灰度转换一致即可，二维码是纯黑白，误差无影响
                    luminances[y * width + x] = (byte) ((r * 299 + g * 587 + b * 114) / 1000);
                }
            }
        }

        @Override
        public byte[] getRow(int y, byte[] row) {
            int width = getWidth();
            if (row == null || row.length < width) {
                row = new byte[width];
            }
            System.arraycopy(luminances, y * width, row, 0, width);
            return row;
        }

        @Override
        public byte[] getMatrix() {
            return luminances;
        }
    }
}
