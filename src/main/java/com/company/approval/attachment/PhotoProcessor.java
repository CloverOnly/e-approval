package com.company.approval.attachment;

import com.company.approval.common.BusinessException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Locale;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import org.springframework.stereotype.Component;

/**
 * 올린 사진을 줄이고 바로 세워 JPEG로 다시 저장한다.
 * 새로 그린 그림만 저장하므로 원본에 있던 촬영 위치 정보는 남지 않는다.
 */
@Component
public class PhotoProcessor {

    private static final int MAX_SIDE = 2000;
    private static final int RECEIPT_SHORT_SIDE = 1400;
    private static final int RECEIPT_LONG_SIDE = 10_000;
    private static final long MAX_PIXELS = 120_000_000;   // 압축된 작은 파일이 메모리를 다 쓰는 것을 막는다

    public record Photo(byte[] jpeg, int width, int height) {
    }

    /** 원본 크기를 받아 줄일 배율을 정한다. */
    private interface Scale {
        double of(int width, int height);
    }

    public Photo process(byte[] bytes) {
        return process(bytes, (width, height) -> Math.min(1.0, (double) MAX_SIDE / Math.max(width, height)));
    }

    /** 긴 영수증은 긴 쪽에 맞춰 줄이면 글자를 읽을 수 없다. 짧은 쪽을 기준으로 줄인다. */
    public Photo processReceipt(byte[] bytes) {
        return process(bytes, (width, height) -> Math.min(1.0, Math.min(
                (double) RECEIPT_SHORT_SIDE / Math.min(width, height), (double) RECEIPT_LONG_SIDE / Math.max(width, height))));
    }

    private Photo process(byte[] bytes, Scale scale) {
        if (isHeic(bytes)) {
            throw new BusinessException("아이폰 HEIC 사진은 올릴 수 없습니다. "
                    + "아이폰 설정 > 카메라 > 포맷에서 '높은 호환성'을 고르거나 JPG로 바꿔 올려주세요.");
        }
        try {
            BufferedImage upright = resizeAndRotate(decode(bytes, scale), orientation(bytes), scale);
            return new Photo(encode(upright), upright.getWidth(), upright.getHeight());
        } catch (IOException | RuntimeException e) {
            if (e instanceof BusinessException business) {
                throw business;
            }
            throw notPhoto();
        }
    }

    private BufferedImage decode(byte[] bytes, Scale scale) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw notPhoto();
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("png")) {
                    throw notPhoto();
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > MAX_PIXELS) {
                    throw new BusinessException("사진이 너무 큽니다. 크기를 줄여 올려주세요.");
                }
                // 큰 사진은 읽을 때부터 건너뛰며 읽어 메모리를 아낀다
                int step = Math.max(1, (int) (1 / scale.of(width, height)));
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        }
    }

    private BufferedImage resizeAndRotate(BufferedImage source, int orientation, Scale rule) {
        double scale = rule.of(source.getWidth(), source.getHeight());
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        boolean sideways = orientation >= 5;
        BufferedImage target = new BufferedImage(sideways ? height : width, sideways ? width : height,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = target.createGraphics();
        g.setColor(Color.WHITE);   // 투명한 PNG가 검게 나오지 않게 한다
        g.fillRect(0, 0, target.getWidth(), target.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.transform(uprightTransform(orientation, width, height));
        g.drawImage(source, 0, 0, width, height, null);
        g.dispose();
        return target;
    }

    /** EXIF 방향 값 1~8을 바로 세우는 변환. 숫자는 (x, y)가 옮겨 갈 자리의 계수다. */
    private AffineTransform uprightTransform(int orientation, int w, int h) {
        return switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);
            default -> new AffineTransform();
        };
    }

    private byte[] encode(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(output);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(0.85f);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    /** JPEG 앞부분의 EXIF에서 방향(태그 0x0112)만 찾는다. 없으면 1(그대로)이다. */
    private int orientation(byte[] b) {
        if (b.length < 4 || u8(b, 0) != 0xFF || u8(b, 1) != 0xD8) {
            return 1;
        }
        int p = 2;
        while (p + 4 <= b.length && u8(b, p) == 0xFF && u8(b, p + 1) != 0xDA) {
            int length = u8(b, p + 2) << 8 | u8(b, p + 3);
            if (u8(b, p + 1) == 0xE1 && p + 18 <= b.length && ascii(b, p + 4, 4).equals("Exif")) {
                return orientationInTiff(b, p + 10);
            }
            p += 2 + length;
        }
        return 1;
    }

    private int orientationInTiff(byte[] b, int tiff) {
        boolean little = b[tiff] == 'I';
        long directory = tiff + number(b, tiff + 4, 4, little);
        if (directory + 2 > b.length) {
            return 1;
        }
        int start = (int) directory;
        long count = number(b, start, 2, little);
        for (int i = 0; i < count; i++) {
            int entry = start + 2 + i * 12;
            if (entry + 12 > b.length) {
                return 1;
            }
            if (number(b, entry, 2, little) == 0x0112) {
                return (int) number(b, entry + 8, 2, little);
            }
        }
        return 1;
    }

    private long number(byte[] b, int at, int size, boolean little) {
        long value = 0;
        for (int i = 0; i < size; i++) {
            value = value << 8 | u8(b, little ? at + size - 1 - i : at + i);
        }
        return value;
    }

    private boolean isHeic(byte[] b) {
        return b.length > 12 && ascii(b, 4, 4).equals("ftyp");
    }

    private String ascii(byte[] b, int at, int length) {
        return new String(b, at, length, StandardCharsets.US_ASCII);
    }

    private int u8(byte[] b, int at) {
        return b[at] & 0xFF;
    }

    private BusinessException notPhoto() {
        return new BusinessException("사진을 읽지 못했습니다. JPG나 PNG 사진으로 올려주세요.");
    }
}
