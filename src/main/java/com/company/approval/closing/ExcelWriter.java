package com.company.approval.closing;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/** 표 여러 개를 엑셀 파일 하나로 만든다. 글자는 모두 문자로 넣으므로 "=1+1" 같은 가맹점 이름이 수식으로 실행되지 않는다. */
final class ExcelWriter implements AutoCloseable {

    private final XSSFWorkbook book = new XSSFWorkbook();
    private final CellStyle header = book.createCellStyle();
    private final CellStyle number = book.createCellStyle();
    private final CellStyle day = book.createCellStyle();
    private final XSSFCellStyle literal = book.createCellStyle();

    ExcelWriter() {
        Font bold = book.createFont();
        bold.setBold(true);
        header.setFont(bold);
        number.setDataFormat(book.createDataFormat().getFormat("#,##0"));
        day.setDataFormat(book.createDataFormat().getFormat("yyyy-mm-dd"));
        literal.setQuotePrefixed(true);   // 엑셀에서 칸을 고친 뒤 Enter를 눌러도 수식으로 바뀌지 않는다
    }

    void sheet(String name, List<String> titles, List<List<Object>> rows) {
        XSSFSheet sheet = book.createSheet(name);
        XSSFRow first = sheet.createRow(0);
        for (int i = 0; i < titles.size(); i++) {
            XSSFCell cell = first.createCell(i);
            cell.setCellValue(titles.get(i));
            cell.setCellStyle(header);
            sheet.setColumnWidth(i, 16 * 256);
        }
        sheet.createFreezePane(0, 1);
        for (int r = 0; r < rows.size(); r++) {
            XSSFRow row = sheet.createRow(r + 1);
            for (int i = 0; i < rows.get(r).size(); i++) {
                write(row.createCell(i), rows.get(r).get(i));
            }
        }
    }

    private void write(XSSFCell cell, Object value) {
        switch (value) {
            case null -> { }
            case Number amount -> {
                cell.setCellValue(amount.doubleValue());
                cell.setCellStyle(number);
            }
            case LocalDate date -> {
                cell.setCellValue(date);
                cell.setCellStyle(day);
            }
            default -> {
                String text = value.toString();
                cell.setCellValue(text);
                if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
                    cell.setCellStyle(literal);
                }
            }
        }
    }

    byte[] toBytes() {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            book.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void close() throws IOException {
        book.close();
    }
}