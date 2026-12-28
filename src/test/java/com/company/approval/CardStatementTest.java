package com.company.approval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.AccessDeniedException;

/** 명세서 올리기와 카드 내역 등록. */
class CardStatementTest extends CardTestSupport {

    @Test
    void 명세서를_등록하면_사용일의_담당자_내역이_된다() throws Exception {
        long id = upload((HEADER + row(3, "11110001", "가나문구", 11000, 1000L, "승인") + row(4, "11110002", "다라식당", 22000, null, "승인")
                + "합계,,,,,33000,,\n").getBytes(StandardCharsets.UTF_8), "명세서.csv", 33000L);
        assertEquals(0, transactions(id).size(), "등록하기 전에는 내역이 없다");
        String preview = page(accountant, "/accounting/statements/" + id);
        assertTrue(preview.contains("명세서.csv · 최회계"));
        assertTrue(preview.contains("명세서 합계와 일치"));
        assertTrue(preview.contains("합계 줄이라 건너뜁니다"));

        send(accountant, "/accounting/statements/" + id + "/register");
        List<Long> ids = transactions(id);
        assertEquals(2, ids.size());
        assertEquals(idOf(staff), transaction(ids.getFirst()).get("user_id"));
        assertEquals(1000L, transaction(ids.getFirst()).get("vat_amount"));
        assertNull(transaction(ids.get(1)).get("vat_amount"), "명세서에 없는 부가세는 계산해 넣지 않는다");
        assertNull(transaction(ids.get(1)).get("vat_source"));
        assertTrue(page(accountant, "/accounting/statements/" + id).contains("등록한 내역"));
        assertTrue(page(accountant, "/accounting/statements").contains("일치"));
        assertTrue(page(accountant, "/accounting/transactions?month=" + month).contains("가나문구"));
    }

    @Test
    void 같은_파일과_같은_거래는_두_번_등록되지_않는다() throws Exception {
        String first = row(3, "22220001", "가나문구", 11000, null, "승인");
        // 같은 날 같은 곳에서 같은 금액을 두 번 쓴 것은 정상 거래 두 건이다
        String twin = row(5, "", "커피집", 4500, null, "승인");
        assertEquals(3, register(first, twin, twin).size());
        var again = uploadResponse((HEADER + first + twin + twin).getBytes(StandardCharsets.UTF_8), "다른이름.csv", null);
        assertFalse(String.valueOf(again.getRedirectedUrl()).matches(".*/statements/\\d+"), "이름만 바꾼 같은 파일");

        long overlap = upload(HEADER + first + twin + twin + row(9, "22220009", "새가게", 900, null, "승인"));
        assertEquals("1건을 등록했습니다.", send(accountant, "/accounting/statements/" + overlap + "/register"));
    }

    @Test
    void 취소와_부분취소는_원래_거래와_이어지고_합계에서_빠진다() throws Exception {
        List<Long> ids = register(row(2, "33330001", "전부취소", 10000, null, "승인"), row(2, "33330002", "일부취소", 10000, null, "승인"),
                row(6, "33330001", "전부취소", 10000, null, "취소"), row(6, "33330002", "일부취소", -3000, null, "승인"));
        assertEquals("CANCEL", transaction(ids.get(2)).get("kind"));
        assertEquals(-10000L, transaction(ids.get(2)).get("amount"));
        assertEquals(ids.get(0), transaction(ids.get(2)).get("original_id"));
        assertEquals("PARTIAL_CANCEL", transaction(ids.get(3)).get("kind"));
        assertEquals(ids.get(1), transaction(ids.get(3)).get("original_id"));

        String evidences = page(accountant, "/accounting/evidences?month=" + month);
        assertTrue(evidences.contains("7,000원"), "합계는 취소를 뺀 금액");
        assertTrue(page(staff, "/accounting/my").contains("1건 있습니다"), "전부 취소된 거래에는 영수증이 필요 없다");
    }

    @Test
    void MS949_CSV와_엑셀도_읽는다() throws Exception {
        long csv = upload((HEADER + row(3, "44440001", "한글가맹점", 5000, null, "승인")).getBytes(Charset.forName("MS949")), "m.csv", null);
        send(accountant, "/accounting/statements/" + csv + "/register");
        assertEquals("한글가맹점", transaction(transactions(csv).getFirst()).get("merchant_name"));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (XSSFWorkbook book = new XSSFWorkbook()) {
            var sheet = book.createSheet();
            sheet.createRow(0).createCell(0).setCellValue("신한카드 이용대금 명세서");
            String[] titles = {"이용일", "이용카드", "가맹점", "이용금액"};
            var header = sheet.createRow(2);
            var line = sheet.createRow(3);
            for (int i = 0; i < titles.length; i++) {
                header.createCell(i).setCellValue(titles[i]);
            }
            line.createCell(0).setCellValue(month + "-07");
            line.createCell(1).setCellValue("본인" + last4);
            line.createCell(2).setCellValue("엑셀가맹점");
            line.createCell(3).setCellValue(12345);
            book.write(out);
        }
        long excel = upload(out.toByteArray(), "명세서.xlsx", null);
        send(accountant, "/accounting/statements/" + excel + "/register");
        assertEquals(12345L, transaction(transactions(excel).getFirst()).get("amount"));
    }

    @Test
    void 전체_카드번호가_든_파일은_저장하지_않는다() throws Exception {
        String content = "이용일자,카드번호,이용금액\n" + month + "-01,4111-1111-1111-1111,1000\n";
        var response = uploadResponse(content.getBytes(StandardCharsets.UTF_8), "a.csv", null);
        assertFalse(String.valueOf(response.getRedirectedUrl()).matches(".*/statements/\\d+"));
        assertEquals(0L, jdbc.queryForObject("SELECT count(*) FROM card_statements WHERE issuer = ?", Long.class, issuer));
        assertThrows(DataAccessException.class, () -> newCard("PERSONAL", "41111111"), "카드 표에는 네 자리만 들어간다");
    }

    @Test
    void 오류_줄을_빼려면_이유가_있어야_하고_열을_다시_고를_수_있다() throws Exception {
        long id = upload("날,카드번호,어디서,얼마\n" + month + "-03," + last4 + ",가게,1000\n" + month + "-04,,가게,오천원\n");
        assertTrue(refused(accountant, "/accounting/statements/" + id + "/register").contains("열을 골라주세요"));
        send(accountant, "/accounting/statements/" + id + "/mapping", "headerRow", "1", "column_USED_ON", "0", "column_CARD", "1",
                "column_MERCHANT", "2", "column_AMOUNT", "3");
        assertTrue(refused(accountant, "/accounting/statements/" + id + "/register").contains("이유"));
        send(accountant, "/accounting/statements/" + id + "/register", "skipReason", "카드사 안내 줄");
        assertEquals(1, transactions(id).size());

        // 아무도 손대지 않았으면 되돌릴 수 있고, 이력은 지울 수 없다
        assertTrue(refused(accountant, "/accounting/statements/" + id + "/undo").contains("이유"));
        send(accountant, "/accounting/statements/" + id + "/undo", "reason", "열을 잘못 골랐음");
        assertEquals(0, transactions(id).size());
        assertThrows(DataAccessException.class, () -> jdbc.update("DELETE FROM accounting_audit_logs WHERE entity_id = ?", id));
    }

    @Test
    void 영수증이_붙은_명세서는_되돌릴_수_없다() throws Exception {
        long id = upload(HEADER + row(3, "55550001", "가게", 1000, null, "승인"));
        send(accountant, "/accounting/statements/" + id + "/register");
        attach(staff, transactions(id).getFirst());
        assertTrue(refused(accountant, "/accounting/statements/" + id + "/undo", "reason", "취소").contains("되돌릴 수 없습니다"));
    }

    @Test
    void 카드_등록은_관리자만_하고_담당자_기간은_겹치지_않는다() throws Exception {
        String url = "/accounting/cards/" + cardId;
        assertEquals(403, statusCode(accountant, "/accounting/cards"));
        assertTrue(page(admin, "/accounting/cards").contains(last4));
        assertTrue(page(admin, url).contains("홍길동"));
        send(admin, url + "/holder", "userId", "" + idOf(other), "startedOn", month + "-10");
        assertTrue(refused(admin, url + "/holder", "userId", "" + idOf(staff), "startedOn", month + "-10").contains("겹칩니다"));
        List<Long> ids = register(row(9, "66660001", "전날", 1000, null, "승인"), row(10, "66660002", "당일", 1000, null, "승인"));
        assertEquals(idOf(staff), transaction(ids.get(0)).get("user_id"));
        assertEquals(idOf(other), transaction(ids.get(1)).get("user_id"));
        assertTrue(page(admin, "/accounting/audit?type=CARD").contains("담당자 변경"));
        assertThrows(AccessDeniedException.class, () -> settingService.save(staff, java.util.Map.of()), "서비스에서도 권한을 확인한다");
    }
}