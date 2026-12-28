package com.company.approval.evidence;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.multipdf.LayerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.util.Matrix;
import org.springframework.core.io.ClassPathResource;

/** 영수증을 A4 쪽으로 붙인다. 비율을 지키고 잘라내지 않으며, 긴 영수증은 줄이는 대신 여러 쪽으로 나눈다. */
public final class EvidencePages {

    private static final float MARGIN = 36;
    private static final float CAPTION = 24;
    private static final float WIDTH = PDRectangle.A4.getWidth() - 2 * MARGIN;
    private static final float HEIGHT = PDRectangle.A4.getHeight() - 2 * MARGIN - CAPTION;
    private static final float MIN_WIDTH = 300;     // 약 10.6cm. 영수증 종이(8cm)보다 작아지지 않는다
    private static final float OVERLAP = 0.05f;     // 나눈 곳의 글자가 끊기지 않게 앞 쪽의 끝을 다시 보여준다

    private final PDDocument target;
    private final PDFont font;

    public EvidencePages(PDDocument target) throws IOException {
        this.target = target;
        try (var input = new ClassPathResource("fonts/NanumGothic-Regular.ttf").getInputStream()) {
            this.font = PDType0Font.load(target, input);
        }
    }

    public void add(Evidence evidence, byte[] content, String caption) throws IOException {
        if (evidence.isPdf()) {
            addPdf(content, caption);
        } else {
            addImage(content, caption);
        }
    }

    private void addPdf(byte[] content, String caption) throws IOException {
        try (PDDocument source = Loader.loadPDF(content)) {
            LayerUtility layers = new LayerUtility(target);
            int pages = source.getNumberOfPages();
            for (int i = 0; i < pages; i++) {
                PDFormXObject form = layers.importPageAsForm(source, i);
                PDRectangle box = source.getPage(i).getCropBox();
                boolean sideways = source.getPage(i).getRotation() % 180 != 0;
                float width = sideways ? box.getHeight() : box.getWidth();
                float height = sideways ? box.getWidth() : box.getHeight();
                float scale = Math.min(WIDTH / width, HEIGHT / height);
                try (PDPageContentStream page = newPage(caption, i + 1, pages)) {
                    // 돌아간 쪽도 PDFBox가 원래 폭과 높이 안에 세워 주므로, 그 상자를 바른 비율로 다시 편다
                    page.transform(new Matrix(width * scale / box.getWidth(), 0, 0, height * scale / box.getHeight(),
                            MARGIN + (WIDTH - width * scale) / 2, MARGIN + HEIGHT - height * scale));
                    page.drawForm(form);
                }
            }
        }
    }

    private void addImage(byte[] content, String caption) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(content));
        float ratio = (float) image.getHeight() / image.getWidth();
        float width = Math.min(WIDTH, HEIGHT / ratio);
        if (width >= MIN_WIDTH) {
            draw(image, width, caption, 1, 1);
            return;
        }
        int slice = (int) (HEIGHT / MIN_WIDTH * image.getWidth());
        int step = (int) (slice * (1 - OVERLAP));
        int pages = (int) Math.ceil((double) (image.getHeight() - slice) / step) + 1;
        for (int i = 0; i < pages; i++) {
            int top = i * step;
            draw(image.getSubimage(0, top, image.getWidth(), Math.min(slice, image.getHeight() - top)), MIN_WIDTH, caption, i + 1, pages);
        }
    }

    private void draw(BufferedImage image, float width, String caption, int number, int count) throws IOException {
        float height = width * image.getHeight() / image.getWidth();
        try (PDPageContentStream page = newPage(caption, number, count)) {
            page.drawImage(JPEGFactory.createFromImage(target, image, 0.9f), MARGIN + (WIDTH - width) / 2, MARGIN + HEIGHT - height, width, height);
        }
    }

    private PDPageContentStream newPage(String caption, int number, int count) throws IOException {
        PDPage page = new PDPage(PDRectangle.A4);
        target.addPage(page);
        PDPageContentStream content = new PDPageContentStream(target, page);
        content.beginText();
        content.setFont(font, 10);
        content.newLineAtOffset(MARGIN, MARGIN + HEIGHT + 10);
        content.showText(printable(count == 1 ? caption : caption + " (" + number + "/" + count + ")"));
        content.endText();
        return content;
    }

    /** 글꼴에 없는 글자가 하나라도 있으면 PDFBox가 멈춘다. 그런 글자만 네모로 바꾼다. */
    private String printable(String text) {
        StringBuilder result = new StringBuilder();
        text.codePoints().limit(90).forEach(point -> {
            String letter = Character.toString(point);
            try {
                font.encode(letter);
                result.append(letter);
            } catch (IOException | IllegalArgumentException e) {
                result.append('□');
            }
        });
        return result.toString();
    }
}