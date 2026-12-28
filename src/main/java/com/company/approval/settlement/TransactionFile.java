package com.company.approval.settlement;

import com.company.approval.common.BusinessException;
import com.company.approval.common.Hashes;
import com.company.approval.settlement.SettlementData.Category;
import com.company.approval.settlement.SettlementData.Mapping;
import com.company.approval.settlement.SettlementData.SourceKind;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

final class TransactionFile {

    private static final int MAX_ROWS = 10_001;
    private static final int MAX_COLUMNS = 128;
    private static final long MAX_AMOUNT = 999_999_999_999L;
    private static final Charset MS949 = Charset.forName("MS949");
    private static final Pattern DATE = Pattern.compile(
            "^(\\d{4})[-./]?(\\d{1,2})[-./]?(\\d{1,2})\\.?(?:[ T]+(\\d{1,2}):(\\d{2})(?::(\\d{2})(?:\\.\\d+)?)?)?$");
    private static final DateTimeFormatter COMPACT_TIME = DateTimeFormatter.ofPattern("uuuuMMddHHmmss")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final Pattern CARD_PAYMENT = Pattern.compile("(?:카드(?:이용|결제)?대금|카드결제금액|카드청구금액)");

    record Column(int index, String heading, String example) {}

    record Entry(LocalDateTime occurredAt, String description, long debit, long credit, String rowKey,
                 int occurrence, Category category) {}

    private record Value(String display, String value) {
        private static final Value EMPTY = new Value("", "");
    }

    private final List<List<Value>> rows;

    private TransactionFile(List<List<Value>> rows) {
        this.rows = rows;
    }

    static TransactionFile read(String filename, byte[] bytes) {
        String name = filename.toLowerCase(Locale.ROOT);
        try {
            if (name.endsWith(".csv")) {
                return new TransactionFile(csv(bytes));
            }
            if (name.endsWith(".xlsx") || name.endsWith(".xls")) {
                return new TransactionFile(excel(bytes));
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new BusinessException("파일을 읽지 못했습니다. 엑셀 또는 UTF-8·MS949 CSV 파일을 확인해주세요.");
        } catch (RuntimeException e) {
            if (e instanceof BusinessException business) {
                throw business;
            }
            throw new BusinessException("엑셀 파일을 읽지 못했습니다. 파일 형식과 암호 설정을 확인해주세요.");
        }
        throw new BusinessException("거래내역은 XLSX, XLS, CSV 파일로 올려주세요.");
    }

    List<Column> columns(int headerRow) {
        if (headerRow < 1 || headerRow >= rows.size() || rows.get(headerRow - 1).isEmpty()) {
            throw new BusinessException("열 이름이 있는 행 번호와 그 아래 거래내역을 확인해주세요.");
        }
        List<Column> columns = new ArrayList<>();
        int width = rows.stream().mapToInt(List::size).max().orElse(0);
        for (int index = 0; index < width; index++) {
            String example = "";
            for (int row = headerRow; row < Math.min(headerRow + 5, rows.size()) && example.isBlank(); row++) {
                example = at(rows.get(row), index).display();
            }
            columns.add(new Column(index, at(rows.get(headerRow - 1), index).display(), example));
        }
        return columns;
    }

    List<Entry> entries(Mapping mapping, SourceKind kind) {
        List<Column> columns = columns(mapping.headerRow());
        List<Integer> selected = java.util.stream.Stream.of(mapping.dateColumn(), mapping.descriptionColumn(),
                mapping.debitColumn(), mapping.creditColumn(), mapping.referenceColumn()).filter(Objects::nonNull).toList();
        if (selected.stream().anyMatch(index -> index < 0 || index >= columns.size())
                || selected.stream().distinct().count() != selected.size()
                || (mapping.creditColumn() != null && mapping.creditPositive())) {
            throw new BusinessException("각 항목에 서로 다른 열을 선택해주세요. 입금 양수 옵션은 단일 금액 열에서만 쓸 수 있습니다.");
        }
        List<Entry> entries = new ArrayList<>();
        Map<String, Integer> occurrences = new HashMap<>();
        for (int index = mapping.headerRow(); index < rows.size(); index++) {
            List<Value> row = rows.get(index);
            if (row.stream().allMatch(cell -> cell.value().isBlank())) {
                continue;
            }
            try {
                entries.add(entry(row, mapping, kind, occurrences));
            } catch (IllegalArgumentException | ArithmeticException e) {
                throw new BusinessException((index + 1) + "행의 날짜, 거래내용 또는 금액을 확인해주세요. "
                        + "합계·안내 행이 있다면 파일에서 제거해주세요.");
            }
        }
        if (entries.isEmpty()) {
            throw new BusinessException("등록할 거래가 없습니다.");
        }
        return entries;
    }

    private Entry entry(List<Value> row, Mapping mapping, SourceKind kind, Map<String, Integer> occurrences) {
        LocalDateTime occurredAt = date(at(row, mapping.dateColumn()).value());
        String description = clean(at(row, mapping.descriptionColumn()).display());
        long debit = amount(at(row, mapping.debitColumn()).value());
        long credit = amount(at(row, mapping.creditColumn()).value());
        if (mapping.creditColumn() == null) {
            long signed = mapping.creditPositive() ? -debit : debit;
            debit = Math.max(signed, 0);
            credit = Math.max(-signed, 0);
        }
        if (description.isEmpty() || description.length() > 300 || debit < 0 || credit < 0 || (debit > 0) == (credit > 0)) {
            throw new IllegalArgumentException();
        }
        String reference = clean(at(row, mapping.referenceColumn()).display());
        String details = occurredAt + "|" + debit + "|" + credit + "|" + description.toLowerCase(Locale.ROOT);
        String key = reference.isEmpty() ? "row|" + details : "reference|" + reference;
        String rowKey = Hashes.sha256(key.getBytes(StandardCharsets.UTF_8));
        int occurrence = occurrences.merge(rowKey, 1, Integer::sum);
        if (!reference.isEmpty() && occurrence > 1) {
            throw new IllegalArgumentException();
        }
        return new Entry(occurredAt, description, debit, credit, rowKey, occurrence, category(kind, description, credit));
    }

    private static Category category(SourceKind kind, String description, long credit) {
        if (kind == SourceKind.CARD) {
            return credit > 0 ? Category.CARD_REFUND : Category.EXPENSE;
        }
        if (credit > 0) {
            return Category.DEPOSIT;
        }
        return CARD_PAYMENT.matcher(description.replace(" ", "")).find() ? Category.CARD_PAYMENT : Category.BANK_REVIEW;
    }

    private static LocalDateTime date(String text) {
        String value = text.strip();
        try {
            if (value.indexOf('T') > 0) {
                return LocalDateTime.parse(value);
            }
            if (value.matches("[0-9]{14}")) {
                return LocalDateTime.parse(value, COMPACT_TIME);
            }
            var match = DATE.matcher(value);
            if (match.matches()) {
                LocalDate day = LocalDate.of(Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)),
                        Integer.parseInt(match.group(3)));
                if (match.group(4) == null) {
                    return day.atStartOfDay();
                }
                return day.atTime(Integer.parseInt(match.group(4)), Integer.parseInt(match.group(5)),
                        match.group(6) == null ? 0 : Integer.parseInt(match.group(6)));
            }
        } catch (java.time.DateTimeException e) {
            throw new IllegalArgumentException(e);
        }
        throw new IllegalArgumentException();
    }

    private static long amount(String text) {
        String value = text.strip().replace("₩", "").replace("원", "").strip();
        if (value.isEmpty() || value.equals("-")) {
            return 0;
        }
        if (value.startsWith("(") && value.endsWith(")")) {
            value = "-" + value.substring(1, value.length() - 1);
        }
        if (!value.matches("[+-]?(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:\\.0+)?")) {
            throw new IllegalArgumentException();
        }
        long amount = new BigDecimal(value.replace(",", "")).longValueExact();
        if (amount < -MAX_AMOUNT || amount > MAX_AMOUNT) {
            throw new IllegalArgumentException();
        }
        return amount;
    }

    static String clean(String text) {
        return text.replaceAll("[\\p{Cntrl}\\p{Z}]+", " ").strip();
    }

    private static Value at(List<Value> row, Integer index) {
        return index == null || index >= row.size() ? Value.EMPTY : row.get(index);
    }

    private static List<List<Value>> csv(byte[] bytes) throws IOException {
        String content;
        try {
            content = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            content = MS949.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        }
        if (content.startsWith("\uFEFF")) {
            content = content.substring(1);
        }
        List<List<Value>> rows = new ArrayList<>();
        CSVFormat format = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).get();
        try (CSVParser parser = CSVParser.parse(content, format)) {
            for (var record : parser) {
                checkDimensions(rows.size() + 1, record.size());
                rows.add(record.stream().map(value -> new Value(value, value)).toList());
            }
        }
        return rows;
    }

    private static List<List<Value>> excel(byte[] bytes) throws IOException {
        List<List<Value>> rows = new ArrayList<>();
        try (Workbook book = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Sheet sheet = book.getSheetAt(0);
            DataFormatter formatter = new DataFormatter(Locale.KOREA);
            formatter.setUseCachedValuesForFormulaCells(true);
            checkDimensions(sheet.getLastRowNum() + 1, 0);
            for (int index = 0; index <= sheet.getLastRowNum(); index++) {
                Row sheetRow = sheet.getRow(index);
                int width = sheetRow == null ? 0 : Math.max(0, sheetRow.getLastCellNum());
                checkDimensions(index + 1, width);
                List<Value> row = new ArrayList<>(width);
                for (int column = 0; column < width; column++) {
                    row.add(excelValue(sheetRow.getCell(column), formatter));
                }
                rows.add(row);
            }
        }
        return rows;
    }

    private static Value excelValue(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return Value.EMPTY;
        }
        String display = formatter.formatCellValue(cell);
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        if (type != CellType.NUMERIC) {
            return new Value(display, display);
        }
        String value = DateUtil.isCellDateFormatted(cell) ? cell.getLocalDateTimeCellValue().withNano(0).toString()
                : BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
        return new Value(display, value);
    }

    private static void checkDimensions(int rows, int columns) {
        if (rows > MAX_ROWS || columns > MAX_COLUMNS) {
            throw new BusinessException("한 파일에 제목과 거래내역을 포함해 10,001행, 128열까지 올릴 수 있습니다.");
        }
    }
}
