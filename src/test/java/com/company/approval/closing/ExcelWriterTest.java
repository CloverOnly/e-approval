package com.company.approval.closing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class ExcelWriterTest {

    @Test
    void writesBlankNumberDateAndLiteralText() throws Exception {
        LocalDate date = LocalDate.of(2027, 1, 1);
        try (ExcelWriter writer = new ExcelWriter()) {
            writer.sheet("test", List.of("blank", "amount", "date", "text"),
                    List.of(Arrays.asList(null, 1250L, date, "=1+1")));
            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(writer.toBytes()))) {
                var row = workbook.getSheetAt(0).getRow(1);
                assertEquals(CellType.BLANK, row.getCell(0).getCellType());
                assertEquals(1250.0, row.getCell(1).getNumericCellValue());
                assertEquals(date, row.getCell(2).getLocalDateTimeCellValue().toLocalDate());
                assertEquals(CellType.STRING, row.getCell(3).getCellType());
                assertEquals("=1+1", row.getCell(3).getStringCellValue());
                assertTrue(row.getCell(3).getCellStyle().getQuotePrefixed());
            }
        }
    }
}
