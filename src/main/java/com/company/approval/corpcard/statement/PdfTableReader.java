package com.company.approval.corpcard.statement;

import com.company.approval.common.BusinessException;
import com.company.approval.corpcard.CardNumbers;
import java.awt.geom.GeneralPath;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * PDF에 그려진 표를 글자 표로 읽는다. 글자만 뽑으면 "55,17055,1700"처럼 옆 칸과 붙으므로 표의 선으로 칸을 나눈다.
 * 좌표는 쪽의 왼쪽 위를 (0, 0)으로 본다.
 */
final class PdfTableReader {

    private static final int MAX_PAGES = 100;
    private static final float NEAR = 1.5f;     // 이보다 가까운 선은 같은 선으로 본다
    private static final float MIN_ROW = 4;     // 두 줄로 그은 테두리를 줄로 세지 않는다

    /** 가로선이면 at이 y, from~to가 x 범위다. 세로선은 반대다. */
    private record Line(float at, float from, float to) {
        boolean covers(float point) { return from - NEAR <= point && point <= to + NEAR; }
    }

    private record Glyph(String text, float left, float right, float middle, float size) {
        float center() { return (left + right) / 2; }
    }

    private PdfTableReader() {
    }

    static List<List<String>> read(byte[] content) {
        try (PDDocument document = Loader.loadPDF(content)) {
            if (document.getNumberOfPages() > MAX_PAGES) {
                throw new BusinessException("PDF는 " + MAX_PAGES + "쪽까지 올릴 수 있습니다. 파일을 나눠 올려주세요.");
            }
            List<List<String>> table = new ArrayList<>();
            for (int i = 0; i < document.getNumberOfPages(); i++) {
                addPage(table, readPage(document, i));
                StatementReader.checkSize(table.size());
            }
            if (table.isEmpty()) {
                throw new BusinessException("PDF에서 표를 찾지 못했습니다. 종이를 스캔한 파일은 읽을 수 없으니 카드사에서 받은 PDF나 엑셀 파일을 올려주세요.");
            }
            return table;
        } catch (InvalidPasswordException e) {
            throw new BusinessException("암호가 걸린 PDF입니다. 암호를 풀고 다시 저장해 올려주세요.");
        } catch (IOException | RuntimeException e) {
            if (e instanceof BusinessException business) {
                throw business;
            }
            throw new BusinessException("PDF 파일을 읽지 못했습니다. 파일이 열리는지 확인하거나 엑셀 파일로 올려주세요.");
        }
    }

    /** 쪽마다 되풀이되는 제목 줄은 첫 쪽의 것만 남긴다. 숫자가 있는 줄은 내역일 수 있어 빼지 않는다. */
    private static void addPage(List<List<String>> table, List<List<String>> page) {
        int repeated = 0;
        while (repeated < page.size() && repeated < table.size() && page.get(repeated).equals(table.get(repeated))
                && page.get(repeated).stream().noneMatch(cell -> cell.matches("(?s).*[0-9].*"))) {
            repeated++;
        }
        table.addAll(page.subList(repeated, page.size()));
    }

    private static List<List<String>> readPage(PDDocument document, int index) throws IOException {
        Lines lines = new Lines(document.getPage(index));
        lines.processPage(document.getPage(index));
        List<Glyph> rest = glyphs(document, index + 1);
        List<Float> ys = positions(lines.horizontal);

        List<List<String>> rows = new ArrayList<>();
        for (int i = 0; i + 1 < ys.size(); i++) {
            float top = ys.get(i);
            float bottom = ys.get(i + 1);
            float middle = (top + bottom) / 2;
            List<Float> xs = positions(lines.vertical.stream().filter(line -> line.covers(middle)).toList());
            if (bottom - top < MIN_ROW || xs.size() < 2) {
                continue;
            }
            List<String> row = new ArrayList<>();
            for (int c = 0; c + 1 < xs.size() && c < StatementReader.MAX_COLUMNS; c++) {
                row.add(cell(lines.horizontal, ys, i, xs.get(c), xs.get(c + 1), rest));
            }
            if (row.stream().anyMatch(cell -> !cell.isEmpty())) {
                rows.add(row);
            }
        }
        // 표 밖의 글자는 버리지만, 원본 파일을 보관하므로 전체 카드번호가 있는지는 확인한다
        if (textLines(rest).stream().anyMatch(CardNumbers::containsFullNumber)) {
            throw new BusinessException(StatementReader.FULL_NUMBER);
        }
        return rows;
    }

    /** 위아래로 합친 칸의 글자는 맨 아래 줄에 넣는다. 그래야 두 줄짜리 제목이 마지막 제목 줄 하나에 모인다. */
    private static String cell(List<Line> horizontal, List<Float> ys, int row, float left, float right, List<Glyph> rest) {
        float x = (left + right) / 2;
        float bottom = ys.get(row + 1);
        if (!hasLine(horizontal, bottom, x)) {
            return "";
        }
        int first = row;
        while (first > 0 && !hasLine(horizontal, ys.get(first), x)) {
            first--;
        }
        float top = ys.get(first);
        List<Glyph> inside = rest.stream().filter(g -> g.center() > left && g.center() < right
                && g.middle() > top && g.middle() < bottom).toList();
        rest.removeAll(inside);
        return join(textLines(inside));
    }

    private static boolean hasLine(List<Line> horizontal, float y, float x) {
        return horizontal.stream().anyMatch(line -> Math.abs(line.at() - y) <= NEAR && line.covers(x));
    }

    private static List<Float> positions(List<Line> lines) {
        List<Float> result = new ArrayList<>();
        for (float at : lines.stream().map(Line::at).sorted().toList()) {
            if (result.isEmpty() || at - result.get(result.size() - 1) > NEAR) {
                result.add(at);
            }
        }
        return result;
    }

    /** 칸이 좁아 한글 낱말 가운데서 줄이 바뀐 것은 붙이고, 나머지는 띄운다. */
    private static String join(List<String> lines) {
        StringBuilder text = new StringBuilder();
        for (String line : lines) {
            if (!text.isEmpty() && !(isHangul(text.charAt(text.length() - 1)) && isHangul(line.charAt(0)))) {
                text.append(' ');
            }
            text.append(line);
        }
        return text.toString();
    }

    private static boolean isHangul(char c) {
        return c >= '가' && c <= '힣';
    }

    private static List<String> textLines(List<Glyph> glyphs) {
        List<List<Glyph>> lines = new ArrayList<>();
        for (Glyph glyph : glyphs.stream().sorted(Comparator.comparing(Glyph::middle)).toList()) {
            if (lines.isEmpty() || glyph.middle() - lines.get(lines.size() - 1).get(0).middle() > glyph.size() * 0.4f) {
                lines.add(new ArrayList<>());
            }
            lines.get(lines.size() - 1).add(glyph);
        }
        return lines.stream().map(PdfTableReader::textLine).toList();
    }

    private static String textLine(List<Glyph> line) {
        StringBuilder text = new StringBuilder();
        Glyph before = null;
        for (Glyph glyph : line.stream().sorted(Comparator.comparing(Glyph::left)).toList()) {
            if (before != null && glyph.left() - before.right() > glyph.size() * 0.15f) {
                text.append(' ');
            }
            text.append(glyph.text());
            before = glyph;
        }
        return text.toString();
    }

    private static List<Glyph> glyphs(PDDocument document, int page) throws IOException {
        List<Glyph> glyphs = new ArrayList<>();
        PDFTextStripper stripper = new PDFTextStripper() {
            @Override
            protected void writeString(String text, List<TextPosition> positions) {
                for (TextPosition p : positions) {
                    if (p.getUnicode() != null && !p.getUnicode().isBlank()) {
                        glyphs.add(new Glyph(p.getUnicode(), p.getXDirAdj(), p.getXDirAdj() + p.getWidthDirAdj(),
                                p.getYDirAdj() - p.getHeightDir() / 2, p.getYScale()));
                    }
                }
            }
        };
        stripper.setStartPage(page);
        stripper.setEndPage(page);
        stripper.getText(document);
        return glyphs;
    }

    /** 쪽에 그려진 가로선과 세로선을 모은다. 아주 얇은 사각형으로 그린 선도 선으로 본다. */
    private static final class Lines extends PDFGraphicsStreamEngine {

        private final List<Line> horizontal = new ArrayList<>();
        private final List<Line> vertical = new ArrayList<>();
        private final GeneralPath path = new GeneralPath();
        private final PDRectangle box;

        Lines(PDPage page) {
            super(page);
            box = page.getCropBox();
        }

        private void add(double x1, double y1, double x2, double y2) {
            float left = (float) Math.min(x1, x2) - box.getLowerLeftX();
            float right = (float) Math.max(x1, x2) - box.getLowerLeftX();
            float top = box.getUpperRightY() - (float) Math.max(y1, y2);
            float bottom = box.getUpperRightY() - (float) Math.min(y1, y2);
            if (bottom - top <= NEAR && right - left > NEAR) {
                horizontal.add(new Line((top + bottom) / 2, left, right));
            } else if (right - left <= NEAR && bottom - top > NEAR) {
                vertical.add(new Line((left + right) / 2, top, bottom));
            }
        }

        @Override
        public void strokePath() {
            double[] point = new double[6];
            double startX = 0;
            double startY = 0;
            double x = 0;
            double y = 0;
            for (PathIterator i = path.getPathIterator(null); !i.isDone(); i.next()) {
                switch (i.currentSegment(point)) {
                    case PathIterator.SEG_MOVETO -> {
                        startX = x = point[0];
                        startY = y = point[1];
                    }
                    case PathIterator.SEG_LINETO -> {
                        add(x, y, point[0], point[1]);
                        x = point[0];
                        y = point[1];
                    }
                    case PathIterator.SEG_CUBICTO -> {
                        x = point[4];
                        y = point[5];
                    }
                    case PathIterator.SEG_CLOSE -> {
                        add(x, y, startX, startY);
                        x = startX;
                        y = startY;
                    }
                    default -> { }
                }
            }
            path.reset();
        }

        @Override
        public void fillPath(int windingRule) {
            Rectangle2D bounds = path.getBounds2D();
            add(bounds.getMinX(), bounds.getMinY(), bounds.getMaxX(), bounds.getMaxY());
            path.reset();
        }

        @Override
        public void fillAndStrokePath(int windingRule) {
            strokePath();
        }

        @Override
        public void appendRectangle(Point2D p0, Point2D p1, Point2D p2, Point2D p3) {
            path.moveTo(p0.getX(), p0.getY());
            path.lineTo(p1.getX(), p1.getY());
            path.lineTo(p2.getX(), p2.getY());
            path.lineTo(p3.getX(), p3.getY());
            path.closePath();
        }

        @Override
        public void moveTo(float x, float y) {
            path.moveTo(x, y);
        }

        @Override
        public void lineTo(float x, float y) {
            if (path.getCurrentPoint() == null) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }

        @Override
        public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {
            if (path.getCurrentPoint() == null) {
                path.moveTo(x3, y3);
            } else {
                path.curveTo(x1, y1, x2, y2, x3, y3);
            }
        }

        @Override
        public Point2D getCurrentPoint() {
            return path.getCurrentPoint();
        }

        @Override
        public void closePath() {
            if (path.getCurrentPoint() != null) {
                path.closePath();
            }
        }

        @Override
        public void endPath() {
            path.reset();
        }

        @Override
        public void drawImage(PDImage image) {
        }

        @Override
        public void clip(int windingRule) {
        }

        @Override
        public void shadingFill(COSName name) {
        }
    }
}
