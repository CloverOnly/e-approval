package com.company.approval.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.company.approval.common.BusinessException;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class PhotoProcessorTest {

    private final PhotoProcessor processor = new PhotoProcessor();

    @Test
    void 옆으로_찍힌_사진을_바로_세우고_EXIF를_지운다() throws Exception {
        // 왼쪽 반만 빨간 사진. 방향 6은 오른쪽으로 90도 돌려 봐야 하므로 위쪽 반이 빨갛게 된다.
        PhotoProcessor.Photo photo = processor.process(withOrientation(halfRed(400, 200), 6));

        assertThat(photo.width()).isEqualTo(200);
        assertThat(photo.height()).isEqualTo(400);
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(photo.jpeg()));
        assertThat(new Color(image.getRGB(100, 50)).getGreen()).isLessThan(60);
        assertThat(new Color(image.getRGB(100, 350)).getGreen()).isGreaterThan(200);
        assertThat(new String(photo.jpeg(), StandardCharsets.ISO_8859_1)).doesNotContain("Exif");
    }

    @Test
    void 큰_사진은_긴_변을_2000으로_줄인다() throws Exception {
        PhotoProcessor.Photo photo = processor.process(halfRed(5000, 2500));
        assertThat(photo.width()).isEqualTo(2000);
        assertThat(photo.height()).isEqualTo(1000);
    }

    @Test
    void 아이폰_HEIC는_바꾸는_방법을_알려준다() {
        byte[] heic = "\0\0\0\u0018ftypheic\0\0\0\0".getBytes(StandardCharsets.ISO_8859_1);
        assertThatThrownBy(() -> processor.process(heic))
                .isInstanceOf(BusinessException.class).hasMessageContaining("높은 호환성");
    }

    private byte[] halfRed(int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                image.setRGB(x, y, x < width / 2 ? 0xFF0000 : 0xFFFFFF);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpeg", out);
        return out.toByteArray();
    }

    /** JPEG 맨 앞에 방향 값만 든 EXIF를 끼워 넣는다. */
    private byte[] withOrientation(byte[] jpeg, int orientation) {
        byte[] exif = {(byte) 0xFF, (byte) 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0,
                'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 1, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientation, 0, 0, 0, 0, 0, 0};
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(jpeg, 0, 2);
        out.write(exif, 0, exif.length);
        out.write(jpeg, 2, jpeg.length - 2);
        return out.toByteArray();
    }
}
