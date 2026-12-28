package com.company.approval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.company.approval.corpcard.AccountingSettingService;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

/** 법인카드 테스트가 함께 쓰는 준비. 테스트마다 새 카드사와 카드, 다른 달을 써서 서로 섞이지 않게 한다. */
abstract class CardTestSupport extends FlowTestSupport {

    static final String HEADER = "이용일자,카드번호,승인번호,가맹점명,사업자번호,이용금액,부가세,승인구분\n";

    @Autowired AccountingSettingService settingService;

    String accountant;
    String issuer;
    String last4;
    long cardId;
    String month;   // yyyy-MM

    @BeforeEach
    void createCard() {
        accountant = newUser("최회계", "과장", "ACCOUNTANT");
        issuer = "시험" + newEmployeeNo();
        last4 = "%04d".formatted(ThreadLocalRandom.current().nextInt(10_000));
        month = "%d-%02d".formatted(ThreadLocalRandom.current().nextInt(2100, 9000), ThreadLocalRandom.current().nextInt(1, 13));
        cardId = newCard("PERSONAL", last4);
        jdbc.update("INSERT INTO corporate_card_holders (card_id, user_id, started_on) VALUES (?, ?, DATE '2020-01-01')", cardId, idOf(staff));
        jdbc.update("INSERT INTO accounts (kind, name) VALUES ('ACCOUNT', '부가세대급금') ON CONFLICT DO NOTHING");
        settingService.save(accountant, Map.of("PAYABLE_ACCOUNT", "미지급금", "VAT_ACCOUNT", "부가세대급금", "BANK_ACCOUNT", "보통예금"));
    }

    long newCard(String type, String number) {
        return jdbc.queryForObject("INSERT INTO corporate_cards (issuer, card_name, last4, card_type) VALUES (?, '시험카드', ?, ?) RETURNING id",
                Long.class, issuer, number, type);
    }

    long idOf(String loginId) {
        return jdbc.queryForObject("SELECT id FROM users WHERE login_id = ?", Long.class, loginId);
    }

    /** 명세서 한 줄. day는 그 달의 날짜다. */
    String row(int day, String approvalNo, String merchant, long amount, Long vat, String kind) {
        return "%s-%02d,****-****-****-%s,%s,%s,,%d,%s,%s\n".formatted(month, day, last4, approvalNo, merchant, amount,
                vat == null ? "" : vat, kind);
    }

    long upload(String content) throws Exception {
        return upload(content.getBytes(StandardCharsets.UTF_8), "명세서.csv", null);
    }

    long upload(byte[] content, String name, Long total) throws Exception {
        MockHttpServletResponse response = uploadResponse(content, name, total);
        assertNotNull(response.getRedirectedUrl());
        return Long.parseLong(response.getRedirectedUrl().replaceAll(".*/", ""));
    }

    MockHttpServletResponse uploadResponse(byte[] content, String name, Long total) throws Exception {
        var request = multipart("/accounting/statements").file(new MockMultipartFile("file", name, "text/csv", content));
        if (total != null) {
            request.param("declaredTotal", "%,d".formatted(total));
        }
        return mvc.perform(request.param("issuer", issuer).with(user(accountant)).with(csrf())).andReturn().getResponse();
    }

    /** 올리고 바로 등록한다. 등록된 내역 번호를 파일의 순서대로 돌려준다. */
    List<Long> register(String... rows) throws Exception {
        long id = upload(HEADER + String.join("", rows));
        send(accountant, "/accounting/statements/" + id + "/register");
        return transactions(id);
    }

    List<Long> transactions(long statementId) {
        return jdbc.queryForList("SELECT id FROM card_transactions WHERE statement_id = ? ORDER BY row_no", Long.class, statementId);
    }

    /** 보내고 성공 안내를 돌려준다. 실패하면 테스트가 멈춘다. */
    String send(String who, String url, String... values) throws Exception {
        var flash = result(who, url, values);
        assertEquals(null, flash.get("error"), url);
        assertNotNull(flash.get("message"), url);
        return (String) flash.get("message");
    }

    /** 보내고 거절 이유를 돌려준다. */
    String refused(String who, String url, String... values) throws Exception {
        var flash = result(who, url, values);
        assertNotNull(flash.get("error"), url + " 요청이 거절되어야 한다: " + flash);
        return (String) flash.get("error");
    }

    private org.springframework.web.servlet.FlashMap result(String who, String url, String... values) throws Exception {
        var request = post(url);
        for (int i = 0; i < values.length; i += 2) {
            request.param(values[i], values[i + 1]);
        }
        return mvc.perform(request.with(user(who)).with(csrf())).andReturn().getFlashMap();
    }

    int statusCode(String who, String url) throws Exception {
        return mvc.perform(get(url).with(user(who))).andReturn().getResponse().getStatus();
    }

    String page(String who, String url) throws Exception {
        MockHttpServletResponse response = mvc.perform(get(url).with(user(who))).andReturn().getResponse();
        assertEquals(200, response.getStatus(), url);
        return response.getContentAsString(StandardCharsets.UTF_8);
    }

    Map<String, Object> flash(String who, long transactionId, MockMultipartFile... files) throws Exception {
        var request = multipart("/accounting/my/" + transactionId + "/evidences");
        for (MockMultipartFile file : files) {
            request.file(file);
        }
        return mvc.perform(request.param("kind", "CARD_SLIP").with(user(who)).with(csrf())).andReturn().getFlashMap();
    }

    void attach(String who, long transactionId) throws Exception {
        assertEquals("영수증을 올렸습니다.", flash(who, transactionId, photo("files")).get("message"));
    }

    MockMultipartFile photo(String field) {
        return new MockMultipartFile(field, "영수증.png", "image/png", image(400, 700, Color.GRAY));
    }

    byte[] pdfFile(int pages) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) {
                document.addPage(new PDPage());
            }
            document.save(out);
            return out.toByteArray();
        }
    }

    Map<String, Object> transaction(long id) {
        return jdbc.queryForMap("SELECT * FROM card_transactions WHERE id = ?", id);
    }

    long evidenceOf(long transactionId) {
        return jdbc.queryForObject("SELECT max(id) FROM evidences WHERE transaction_id = ?", Long.class, transactionId);
    }

    // ---------- 전표 ----------

    void ready(long transactionId, String account, String vat) throws Exception {
        postForm(accountant, "/accounting/transactions/assign", "ids", "" + transactionId, "accountName", account, "vatStatus", vat);
    }

    long create(long transactionId) throws Exception {
        String url = postForm(accountant, "/accounting/vouchers", "ids", "" + transactionId, "grouping", "ONE").getRedirectedUrl();
        assertTrue(url.matches("/documents/transfer/\\d+/edit"), url);
        return Long.parseLong(url.replaceAll("\\D", ""));
    }

    String createRefused(long transactionId) throws Exception {
        return refused(accountant, "/accounting/vouchers", "ids", "" + transactionId);
    }

    MockHttpServletResponse postForm(String who, String url, String... values) throws Exception {
        var request = post(url);
        for (int i = 0; i < values.length; i += 2) {
            request.param(values[i], values[i + 1]);
        }
        return mvc.perform(request.with(user(who)).with(csrf())).andReturn().getResponse();
    }

    MockHttpServletResponse submitVoucher(long id, String debit, String debitAmount, String credit, String creditAmount) throws Exception {
        return mvc.perform(multipart("/documents/transfer").param("action", "submit").param("id", "" + id).param("version", "" + version(id))
                .param("writtenOn", month + "-28").param("rows[0].debit.accountName", debit).param("rows[0].debit.amount", debitAmount)
                .param("rows[0].credit.accountName", credit).param("rows[0].credit.amount", creditAmount)
                .with(user(accountant)).with(csrf())).andReturn().getResponse();
    }

    /** 저장된 초안을 고치지 않고 그대로 올린다. */
    void submitSaved(long id) throws Exception {
        var request = multipart("/documents/transfer").param("action", "submit").param("id", "" + id).param("version", "" + version(id))
                .param("writtenOn", month + "-28");
        for (Map<String, Object> line : jdbc.queryForList("SELECT * FROM voucher_lines WHERE document_id = ? AND amount IS NOT NULL", id)) {
            String name = "rows[" + ((int) line.get("line_no") - 1) + "]." + line.get("side").toString().toLowerCase();
            request.param(name + ".accountName", line.get("account_name").toString());
            request.param(name + ".amount", line.get("amount").toString());
            request.param(name + ".description", String.valueOf(line.get("description")));
        }
        assertEquals("/documents/" + id, mvc.perform(request.with(user(accountant)).with(csrf())).andReturn().getResponse().getRedirectedUrl());
    }
}
