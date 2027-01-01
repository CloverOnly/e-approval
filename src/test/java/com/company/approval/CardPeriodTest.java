package com.company.approval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.company.approval.closing.PeriodMapper;
import com.company.approval.closing.PeriodService;
import com.company.approval.common.Hashes;
import com.company.approval.corpcard.TransactionCheck;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 월 마감과 세무사무실 제출자료. */
class CardPeriodTest extends CardTestSupport {

    @Autowired PeriodService periodService;
    @Autowired PeriodMapper periodMapper;
    @Autowired PlatformTransactionManager transactions;

    @Test
    void 확인할_것의_수와_눌렀을_때_나오는_목록이_같다() throws Exception {
        List<Long> ids = register(row(1, "30000001", "같은가게", 1000, null, "승인"), row(1, "30000002", "같은가게", 1000, null, "승인"),
                row(2, "30000003", "큰취소", 500, null, "승인"), row(3, "30000003", "큰취소", 700, null, "부분취소"),
                row(4, "30000004", "짝없는취소", 300, null, "취소"));
        Map<String, Integer> checks = checks();
        assertEquals(2, checks.get(TransactionCheck.DUPLICATE.getLabel()));
        assertEquals(2, checks.get(TransactionCheck.OVER_CANCEL.getLabel()) + checks.get(TransactionCheck.UNMATCHED_CANCEL.getLabel()));
        assertEquals(5, checks.get(TransactionCheck.NO_ACCOUNT.getLabel()));
        assertEquals(5, checks.get(TransactionCheck.NO_VOUCHER.getLabel()));
        assertEquals(1, checks.get("명세서 합계를 쓰지 않았거나 등록 합계와 다름"));
        for (PeriodService.Check check : periodService.checks(YearMonth.parse(month))) {
            if (check.link() != null && check.link().startsWith("/accounting/transactions")) {
                String page = page(accountant, check.link().replace("&amp;", "&"));
                long shown = ids.stream().filter(id -> page.contains("href=\"/accounting/transactions/" + id + "\"")).count();
                assertEquals(check.count(), shown, check.label());
            }
        }
        String page = page(accountant, "/accounting/periods?month=" + month);
        assertTrue(page.contains("확인할 것이 남았는데도 마감하는 이유"));
        assertTrue(page(accountant, "/accounting/exports?month=" + month).contains("아직 마감하지 않은 달"));
    }

    @Test
    void 남은_문제가_있으면_이유를_적어야_마감되고_그대로_기록된다() throws Exception {
        register(row(1, "30000011", "가게", 1000, null, "승인"));
        assertTrue(refused(accountant, "/accounting/periods/close", "month", month).contains("이유를 적어주세요"));
        assertTrue(refused(accountant, "/accounting/periods/reopen", "month", month, "reason", "그냥").contains("마감한 달이 아닙니다"));
        close();
        assertTrue(refused(accountant, "/accounting/periods/close", "month", month, "reason", "또").contains("이미 마감"));
        assertTrue(refused(accountant, "/accounting/periods/reopen", "month", month, "reason", " ").contains("이유를 적어주세요"));
        send(accountant, "/accounting/periods/reopen", "month", month, "reason", "영수증 추가");

        List<Map<String, Object>> events = jdbc.queryForList(
                "SELECT action, reason, check_result::text AS problems FROM period_events WHERE period_month = ? ORDER BY id", firstDay());
        assertEquals(List.of("CLOSE", "REOPEN"), events.stream().map(event -> event.get("action")).toList());
        assertTrue(events.get(0).get("problems").toString().contains("전표 없음"));
        assertThrows(DataAccessException.class, () -> jdbc.update("DELETE FROM period_events WHERE period_month = ?", firstDay()));
        assertThrows(DataAccessException.class, () -> jdbc.update("UPDATE period_events SET reason = 'x' WHERE period_month = ?", firstDay()));
        assertTrue(page(accountant, "/accounting/periods?month=" + month).contains("영수증 추가"));
    }

    @Test
    void 모두_처리한_지난_달은_이유_없이_마감된다() throws Exception {
        month = "%d-%02d".formatted(ThreadLocalRandom.current().nextInt(1200, 1900), ThreadLocalRandom.current().nextInt(1, 13));
        jdbc.update("UPDATE corporate_card_holders SET started_on = DATE '1000-01-01' WHERE card_id = ?", cardId);
        long statement = upload((HEADER + row(1, "30000021", "가게", 1000, null, "승인")).getBytes(StandardCharsets.UTF_8), "명세서.csv", 1000L);
        send(accountant, "/accounting/statements/" + statement + "/register");
        long id = transactions(statement).get(0);
        finish(id);
        assertEquals(Map.of(), checks().entrySet().stream().filter(check -> check.getValue() > 0)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
        send(accountant, "/accounting/periods/close", "month", month);
    }

    @Test
    void 마감한_달은_어느_길로도_고칠_수_없다() throws Exception {
        List<Long> ids = register(row(1, "30000031", "가게", 1000, null, "승인"), row(2, "30000032", "초안가게", 2000, null, "승인"),
                row(3, "30000033", "승인가게", 3000, null, "승인"));
        ready(ids.get(0), "소모품비", "NON_DEDUCTIBLE");
        ready(ids.get(1), "소모품비", "NON_DEDUCTIBLE");
        attach(staff, ids.get(0));
        long evidence = evidenceOf(ids.get(0));
        long draft = create(ids.get(1));
        long approved = finish(ids.get(2));
        long waiting = upload(HEADER + row(9, "30000034", "늦은가게", 9000, null, "승인"));
        long statement = jdbc.queryForObject("SELECT statement_id FROM card_transactions WHERE id = ?", Long.class, ids.get(0));
        List<Map<String, Object>> before = state(ids);
        close();

        String id = "" + ids.get(0);
        closed(refused(accountant, "/accounting/statements/" + waiting + "/register"));
        closed(refused(accountant, "/accounting/statements/" + statement + "/undo", "reason", "잘못"));
        closed(refused(accountant, "/accounting/transactions/assign", "ids", id, "accountName", "접대비"));
        closed(refused(accountant, "/accounting/evidences/review", "ids", id));
        closed(refused(accountant, "/accounting/evidences/request", "ids", id));
        closed(refused(accountant, "/accounting/transactions/" + id, "version", "" + transaction(ids.get(0)).get("version"), "purpose", "몰래"));
        closed(refused(accountant, "/accounting/transactions/" + id + "/supplement", "message", "다시"));
        closed(refused(accountant, "/accounting/transactions/" + id + "/unlink", "evidenceId", "" + evidence, "reason", "잘못"));
        closed(refused(staff, "/accounting/my/" + id, "version", "" + transaction(ids.get(0)).get("version"), "purpose", "몰래"));
        closed(refused(staff, "/accounting/my/" + id + "/lost", "reason", "잃어버림"));
        closed(refused(staff, "/accounting/my/evidences/" + evidence + "/remove", "reason", "잘못"));
        closed(flash(staff, ids.get(0), photo("files")).get("error").toString());
        closed(refused(accountant, "/accounting/vouchers", "ids", id));
        closed(refused(accountant, "/accounting/vouchers/" + draft + "/release", "reason", "다시"));
        closed(refused(accountant, "/accounting/vouchers/" + approved + "/reverse", "reason", "다시"));
        closed(refused(accountant, "/accounting/vouchers/payment", "issuer", issuer, "paidOn", month + "-25", "amount", "1,000"));
        closed(submitVoucher(draft, "소모품비", "2,000", "미지급금", "2,000").getContentAsString(StandardCharsets.UTF_8));
        assertEquals("DRAFT", statusOf(draft));
        assertEquals(before, state(ids), "거절된 요청은 아무것도 바꾸지 않는다");

        send(accountant, "/accounting/periods/reopen", "month", month, "reason", "고칠 것이 있음");
        send(accountant, "/accounting/evidences/review", "ids", id);
    }

    @Test
    void 고치는_중이면_마감은_끝날_때까지_기다린다() throws Exception {
        long id = register(row(1, "30000041", "가게", 1000, null, "승인")).get(0);
        jdbc.update("INSERT INTO accounting_periods (period_month) VALUES (?) ON CONFLICT DO NOTHING", firstDay());
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> editing = pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
                jdbc.queryForList("SELECT status FROM accounting_periods WHERE period_month = ? FOR SHARE", firstDay());
                jdbc.update("UPDATE card_transactions SET account_name = '소모품비' WHERE id = ?", id);
                locked.countDown();
                await(finish);
            }));
            assertTrue(locked.await(10, TimeUnit.SECONDS));
            Future<String> closing = pool.submit(() -> send(accountant, "/accounting/periods/close", "month", month, "reason", "시험"));
            try {
                assertThrows(TimeoutException.class, () -> closing.get(1, TimeUnit.SECONDS));
            } finally {
                finish.countDown();
            }
            editing.get(10, TimeUnit.SECONDS);
            closing.get(10, TimeUnit.SECONDS);
        } finally {
            finish.countDown();
            pool.shutdownNow();
        }
        // 기다린 뒤에 세었으므로 방금 넣은 계정과목이 반영되어 있다
        assertFalse(jdbc.queryForObject("SELECT check_result::text FROM period_events WHERE period_month = ?", String.class, firstDay())
                .contains(TransactionCheck.NO_ACCOUNT.getLabel()));
    }

    @Test
    void 회계_담당자만_마감하고_제출자료를_받는다() throws Exception {
        register(row(1, "30000051", "가게", 1000, null, "승인"));
        for (String who : List.of(staff, ceo, admin)) {
            for (String url : List.of("/accounting/periods", "/accounting/exports", "/accounting/exports/workbook.xlsx?month=" + month,
                    "/accounting/exports/vouchers.pdf?month=" + month)) {
                assertEquals(403, statusCode(who, url), who + " " + url);
            }
            assertEquals(403, postForm(who, "/accounting/periods/close", "month", month, "reason", "몰래").getStatus());
            assertEquals(403, postForm(who, "/accounting/exports/zip", "month", month).getStatus());
        }
        assertFalse(periodService.isClosed(YearMonth.parse(month)));
    }

    @Test
    void 제출자료에_전표와_영수증과_명세서와_엑셀이_들어간다() throws Exception {
        List<Long> ids = register(row(1, "30000061", "=1+1", 3000, null, "승인"), row(2, "30000062", "미처리/가게", 5000, null, "승인"));
        long voucher = finish(ids.get(0));
        MockHttpServletResponse response = zip();
        assertTrue(java.net.URLDecoder.decode(response.getHeader("Content-Disposition"), StandardCharsets.UTF_8).contains("마감전_" + month));
        Map<String, byte[]> files = unzip(response.getContentAsByteArray());
        assertEquals(5, files.size(), files.keySet().toString());
        assertEquals(1, names(files, "1_전표와 증빙/" + docNo(voucher)).size());
        assertEquals(1, names(files, "2_영수증/").size());
        byte[] original = files.get(names(files, "3_카드 명세서 원본/").get(0));
        assertTrue(new String(original, StandardCharsets.UTF_8).startsWith(HEADER), "올린 파일 그대로다");

        String list = new String(files.get("파일목록.txt"), StandardCharsets.UTF_8);
        files.forEach((name, content) -> {
            if (!name.equals("파일목록.txt")) {
                assertTrue(list.contains(Hashes.sha256(content) + "  " + name), name);
            }
        });
        assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM tax_exports WHERE period_month = ? AND NOT closed", Long.class, firstDay()));

        try (XSSFWorkbook book = new XSSFWorkbook(new ByteArrayInputStream(files.get("회계자료.xlsx")))) {
            assertEquals(List.of("카드 사용내역", "계정과목별", "직원별", "전표 목록", "분개", "미제출·소명", "결재 이력", "마감 이력"),
                    java.util.stream.IntStream.range(0, book.getNumberOfSheets()).mapToObj(book::getSheetName).toList());
            XSSFSheet used = book.getSheet("카드 사용내역");
            assertEquals(2, used.getLastRowNum());
            Cell merchant = used.getRow(1).getCell(4);
            assertEquals(CellType.STRING, merchant.getCellType(), "수식으로 실행되지 않는다");
            assertEquals("=1+1", merchant.getStringCellValue());
            assertTrue(merchant.getCellStyle().getQuotePrefixed());
            assertEquals(3000, used.getRow(1).getCell(6).getNumericCellValue());
            XSSFSheet accounts = book.getSheet("계정과목별");
            Row sum = accounts.getRow(accounts.getLastRowNum());
            assertEquals("합계", sum.getCell(0).getStringCellValue());
            assertEquals(8000, sum.getCell(2).getNumericCellValue());
            assertEquals(1, book.getSheet("미제출·소명").getLastRowNum());
            long debit = 0;
            long credit = 0;
            for (Row line : book.getSheet("분개")) {
                if (line.getRowNum() > 0) {
                    long amount = (long) line.getCell(5).getNumericCellValue();
                    debit += line.getCell(2).getStringCellValue().equals("차변") ? amount : 0;
                    credit += line.getCell(2).getStringCellValue().equals("대변") ? amount : 0;
                }
            }
            assertEquals(3000, debit);
            assertEquals(3000, credit);
            assertTrue(book.getSheet("결재 이력").getLastRowNum() >= 2);
        }
        byte[] combined = mvc.perform(get("/accounting/exports/vouchers.pdf").param("month", month).with(user(accountant)))
                .andReturn().getResponse().getContentAsByteArray();
        try (PDDocument pdf = Loader.loadPDF(combined); PDDocument one = Loader.loadPDF(files.get(names(files, "1_").get(0)))) {
            assertEquals(one.getNumberOfPages(), pdf.getNumberOfPages());
        }

        close();
        assertFalse(java.net.URLDecoder.decode(zip().getHeader("Content-Disposition"), StandardCharsets.UTF_8).contains("마감전_"));
        String page = page(accountant, "/accounting/exports?month=" + month);
        assertTrue(page.contains("ZIP을 만든 기록") && page.contains(docNo(voucher)));
    }

    /** 입금전표는 출금전표와 반대로 상대과목이 차변, 계정과목이 대변이다. */
    @Test
    void 입금전표도_회계전표_목록과_분개에_차변과_대변이_맞게_나온다() throws Exception {
        long id = save(staff, "deposit", "accountName", "보통예금", "payer", "우리은행", "lines[0].accountName", "현금",
                "lines[0].description", "우리은행 인출 (식대)", "lines[0].amount", "500,000");
        String edit = page(staff, "/documents/deposit/" + id + "/edit");
        for (String value : List.of("보통예금", "우리은행", "현금", "우리은행 인출 (식대)", "500,000")) {
            assertTrue(edit.contains("value=\"" + value + "\""), value);
        }
        mvc.perform(form(staff, "deposit", "submit", "id", "" + id, "version", "" + version(id), "accountName", "보통예금",
                "payer", "우리은행", "lines[0].accountName", "현금", "lines[0].description", "우리은행 인출 (식대)", "lines[0].amount", "500,000"));
        assertEquals("PENDING", statusOf(id));
        assertTrue(docNo(id).startsWith("입금-2027-"), docNo(id));
        assertTrue(page(accountant, "/accounting/vouchers?month=2027-01").contains("href=\"/documents/" + id + "\""));
        assertEquals(List.of("DEBIT 현금 우리은행 인출 (식대) 500000", "CREDIT 보통예금 우리은행 500000"),
                periodMapper.findLines(List.of(id)).stream()
                        .map(l -> l.side() + " " + l.accountName() + " " + l.description() + " " + l.amount()).toList());

        String refused = mvc.perform(form(staff, "deposit", "submit", "accountName", "보통예금", "lines[0].amount", "1,000"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(refused.contains("입금 내역의 상대과목과 금액을 모두 입력해주세요."));
    }

    /** 내역의 계정과목이 차변이고, 대변은 회계 설정의 예금 계정이다. */
    @Test
    void 출금전표는_내역의_계정과목이_차변이고_대변은_예금_계정이다() throws Exception {
        String form = page(staff, "/documents/payment/new");
        assertFalse(form.contains("지급처") || form.contains("상대과목") || form.contains("name=\"accountName\""));

        long id = submit(staff, "payment", "lines[0].accountName", "통신비", "lines[0].description", "휴대폰", "lines[0].amount", "100,000",
                "lines[1].accountName", "소모품비", "lines[1].description", "복사용지", "lines[1].amount", "7,600");
        String view = page(staff, "/documents/" + id);
        assertTrue(view.contains("통신비") && view.contains("소모품비"));
        assertFalse(view.contains("지급처") || view.contains("<th>상대과목</th>"));
        assertEquals(List.of("DEBIT 통신비 휴대폰 100000", "DEBIT 소모품비 복사용지 7600", "CREDIT 보통예금 null 107600"), journal(id));

        String refused = mvc.perform(form(staff, "payment", "submit", "lines[0].amount", "1,000"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(refused.contains("출금 내역의 계정과목과 금액을 모두 입력해주세요."));
        page(staff, "/documents/payment/" + save(staff, "payment") + "/edit");   // 모두 빈칸인 임시저장도 열린다
    }

    @Test
    void 예전_양식의_출금전표는_그대로_보이고_고치거나_복사하면_새_양식이_된다() throws Exception {
        long id = submit(staff, "payment", "lines[0].accountName", "보통예금", "lines[0].description", "휴대폰", "lines[0].amount", "100,000");
        jdbc.update("UPDATE voucher_details SET account_name = '통신비', payee = '예시통신' WHERE document_id = ?", id);
        jdbc.update("UPDATE voucher_lines SET side = 'CREDIT' WHERE document_id = ?", id);
        List<String> old = List.of("DEBIT 통신비 예시통신 100000", "CREDIT 보통예금 휴대폰 100000");
        assertEquals(old, journal(id));
        String view = page(staff, "/documents/" + id);
        for (String text : List.of("지급처", "예시통신", "상대과목", "보통예금", "통신비")) {
            assertTrue(view.contains(text), text);
        }

        mvc.perform(post("/documents/" + id + "/copy").with(user(staff)).with(csrf()));
        long copy = jdbc.queryForObject("SELECT max(d.id) FROM documents d JOIN users u ON u.id = d.writer_id WHERE u.login_id = ?", Long.class, staff);
        assertTrue(copy > id);
        assertEquals(List.of("DEBIT 통신비 휴대폰 100000", "CREDIT 보통예금 null 100000"), journal(copy));
        assertEquals(old, journal(id));

        jdbc.update("UPDATE documents SET status = 'DRAFT' WHERE id = ?", id);
        String edit = page(staff, "/documents/payment/" + id + "/edit");
        assertTrue(edit.contains("value=\"통신비\"") && edit.contains("value=\"휴대폰\""));
        assertFalse(edit.contains("지급처") || edit.contains("예시통신"));
    }

    @Test
    void 자료가_없는_달도_오류_없이_열린다() throws Exception {
        page(accountant, "/accounting/periods?month=" + month);
        page(accountant, "/accounting/exports?month=" + month);
        assertEquals(List.of("회계자료.xlsx", "파일목록.txt"), List.copyOf(unzip(zip().getContentAsByteArray()).keySet()));
        MockHttpServletResponse pdf = mvc.perform(get("/accounting/exports/vouchers.pdf").param("month", month).with(user(accountant)))
                .andReturn().getResponse();
        assertTrue(pdf.getStatus() < 500, "상태 " + pdf.getStatus());
    }

    // ---------- 도우미 ----------

    private List<String> journal(long id) {
        return periodMapper.findLines(List.of(id)).stream()
                .map(l -> l.side() + " " + l.accountName() + " " + l.description() + " " + l.amount()).toList();
    }

    /** 영수증, 검토, 전표, 결재까지 모두 끝낸다. */
    private long finish(long id) throws Exception {
        attach(staff, id);
        send(accountant, "/accounting/transactions/" + id, "version", "" + transaction(id).get("version"), "purpose", "업무용", "accountName", "소모품비");
        ready(id, "소모품비", "NON_DEDUCTIBLE");
        send(accountant, "/accounting/evidences/review", "ids", "" + id);
        long voucher = create(id);
        submitSaved(voucher);
        mvc.perform(approve(voucher, ceo, "CEO"));
        assertEquals("APPROVED", statusOf(voucher));
        return voucher;
    }

    private void close() throws Exception {
        send(accountant, "/accounting/periods/close", "month", month, "reason", "시험 마감");
    }

    private void closed(String message) {
        assertTrue(message.contains("회계 마감되어 고칠 수 없습니다"), message);
    }

    private LocalDate firstDay() {
        return YearMonth.parse(month).atDay(1);
    }

    private Map<String, Integer> checks() {
        return periodService.checks(YearMonth.parse(month)).stream()
                .collect(Collectors.toMap(PeriodService.Check::label, PeriodService.Check::count));
    }

    /** 내역, 영수증, 전표 연결을 한꺼번에 비교한다. */
    private List<Map<String, Object>> state(List<Long> ids) {
        return ids.stream().map(id -> jdbc.queryForMap("""
                SELECT t.*, (SELECT count(*) FROM evidences e WHERE e.transaction_id = t.id AND e.removed_at IS NULL) AS evidences,
                       (SELECT count(*) FROM card_voucher_links l WHERE l.transaction_id = t.id AND l.released_at IS NULL) AS links,
                       (SELECT count(*) FROM evidence_requests r WHERE r.transaction_id = t.id) AS requests
                  FROM card_transactions t WHERE t.id = ?""", id)).toList();
    }

    private void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private MockHttpServletResponse zip() throws Exception {
        MockHttpServletResponse response = mvc.perform(post("/accounting/exports/zip").param("month", month).with(user(accountant)).with(csrf()))
                .andReturn().getResponse();
        assertEquals(200, response.getStatus());
        return response;
    }

    private Map<String, byte[]> unzip(byte[] content) throws Exception {
        Map<String, byte[]> files = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content), StandardCharsets.UTF_8)) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                files.put(entry.getName(), zip.readAllBytes());
            }
        }
        return files;
    }

    private List<String> names(Map<String, byte[]> files, String prefix) {
        return files.keySet().stream().filter(name -> name.startsWith(prefix)).toList();
    }
}
