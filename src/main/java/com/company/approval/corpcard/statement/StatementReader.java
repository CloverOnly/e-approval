package com.company.approval.corpcard.statement;

import com.company.approval.common.BusinessException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

/** 엑셀(xlsx, xls), CSV, PDF를 글자 표로 읽는다. 어느 열이 무엇인지는 여기서 판단하지 않는다. */
@Component
public class StatementReader {

    static final int MAX_ROWS = 5000;
    static final int MAX_COLUMNS = 60;
    static final String FULL_NUMBER = "가려지지 않은 전체 카드번호가 들어 있어 저장하지 않았습니다. "
            + "카드사에서 번호를 가린 명세서를 받거나, 끝 네 자리만 남기고 지운 뒤 올려주세요.";

    public List<List<String>> read(byte[] content, String extension) {
        List<List<String>> rows = switch (extension) {
            case "csv" -> readCsv(decode(content));
            case "pdf" -> PdfTableReader.read(content);
            default -> readExcel(content);
        };
        while (!rows.isEmpty() && rows.get(rows.size() - 1).stream().allMatch(String::isBlank)) {
            rows.remove(rows.size() - 1);
        }
        if (rows.isEmpty()) {
            throw new BusinessException("파일에 내용이 없습니다. 첫 번째 시트에 내역이 있는지 확인해주세요.");
        }
        return rows;
    }

    private List<List<String>> readExcel(byte[] content) {
        String start = new String(content, 0, Math.min(content.length, 300), StandardCharsets.ISO_8859_1).toLowerCase();
        if (start.contains("<html") || start.contains("<table") || start.contains("<!doctype")) {
            throw new BusinessException("이름만 엑셀인 웹 페이지 파일입니다. 엑셀에서 연 뒤 '다른 이름으로 저장'에서 xlsx로 저장해 올려주세요.");
        }
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(content))) {
            Sheet sheet = workbook.getSheetAt(0);
            checkSize(sheet.getLastRowNum() + 1);
            List<List<String>> rows = new ArrayList<>();
            for (int i = 0; i <= sheet.getLastRowNum(); i++) {
                rows.add(readRow(sheet.getRow(i)));
            }
            return rows;
        } catch (IOException | RuntimeException e) {
            if (e instanceof BusinessException business) {
                throw business;
            }
            throw new BusinessException("엑셀 파일을 읽지 못했습니다. 암호가 걸려 있으면 풀고, xlsx나 csv로 저장해 올려주세요.");
        }
    }

    private List<String> readRow(Row row) {
        List<String> cells = new ArrayList<>();
        if (row != null) {
            for (int i = 0; i < Math.min(row.getLastCellNum(), MAX_COLUMNS); i++) {
                cells.add(text(row.getCell(i)));
            }
        }
        return cells;
    }

    private String text(Cell cell) {
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        return switch (type) {
            case STRING -> cell.getStringCellValue().strip();
            // 큰 숫자가 1.23E10처럼 나오지 않게 한다
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    ? cell.getLocalDateTimeCellValue().toLocalDate().toString()
                    : new BigDecimal(String.valueOf(cell.getNumericCellValue())).stripTrailingZeros().toPlainString();
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> "";
        };
    }

    /** 카드사 CSV는 UTF-8도 있고 예전 한글(MS949)도 있다. UTF-8로 읽히지 않으면 MS949로 본다. */
    private String decode(byte[] content) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            return new String(content, Charset.forName("MS949"));
        }
    }

    /** 따옴표 안의 쉼표와 줄바꿈은 글자로 본다. */
    private List<List<String>> readCsv(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c != '"') {
                    cell.append(c);
                } else if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = false;
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                addCell(row, cell);
            } else if (c == '\n') {
                addCell(row, cell);
                rows.add(row);
                checkSize(rows.size());
                row = new ArrayList<>();
            } else if (c != '\r') {
                cell.append(c);
            }
        }
        if (!cell.isEmpty() || !row.isEmpty()) {
            addCell(row, cell);
            rows.add(row);
        }
        return rows;
    }

    private void addCell(List<String> row, StringBuilder cell) {
        if (row.size() < MAX_COLUMNS) {
            row.add(cell.toString().strip());
        }
        cell.setLength(0);
    }

    static void checkSize(int rows) {
        if (rows > MAX_ROWS) {
            throw new BusinessException("한 번에 " + MAX_ROWS + "줄까지 올릴 수 있습니다. 파일을 나눠 올려주세요.");
        }
    }
}