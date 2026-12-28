package com.company.approval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/** 영수증 등록과 열람 권한, 매칭, 요청, 검토. */
class CardEvidenceTest extends CardTestSupport {

    @Test
    void 다른_직원은_내역도_영수증도_볼_수_없다() throws Exception {
        long id = register(row(3, "10000001", "비밀가게", 5000, null, "승인")).getFirst();
        attach(staff, id);
        String detail = "/accounting/my/" + id;
        String file = "/accounting/my/evidences/" + evidenceOf(id) + "/file";
        for (String who : List.of(staff, accountant)) {
            assertEquals(200, statusCode(who, detail));
            assertEquals(200, statusCode(who, file));
        }
        // 관리자와 사장님도 회계 담당 권한이 없으면 이 주소로는 볼 수 없다
        for (String who : List.of(other, admin, ceo)) {
            assertEquals(404, statusCode(who, detail));
            assertEquals(404, statusCode(who, file));
            assertEquals(403, statusCode(who, "/accounting/transactions/" + id));
            assertEquals(403, statusCode(who, "/accounting/evidences"));
            assertEquals(403, statusCode(who, "/accounting/statements"));
        }
        assertNull(flash(other, id, photo("files")).get("message"));
        assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM evidences WHERE transaction_id = ?", Long.class, id));
        assertTrue(!page(other, "/accounting/my").contains("비밀가게"));
    }

    @Test
    void 사진과_PDF만_받고_내용으로_확인한다() throws Exception {
        long id = register(row(3, "10000002", "가게", 5000, null, "승인")).getFirst();
        assertTrue(flash(staff, id, new MockMultipartFile("files", "가짜.jpg", "image/jpeg", "그림 아님".getBytes())).get("error") != null);
        assertTrue(flash(staff, id, new MockMultipartFile("files", "가짜.pdf", "application/pdf", "%PDF-깨짐".getBytes())).get("error") != null);
        assertTrue(flash(staff, id, new MockMultipartFile("files", "길다.pdf", "application/pdf", pdfFile(21))).get("error") != null);
        assertEquals("NONE", transaction(id).get("evidence_status"));
        assertEquals("영수증을 올렸습니다.", flash(staff, id, new MockMultipartFile("files", "좋다.pdf", "application/pdf", pdfFile(2)), photo("files")).get("message"));
        assertEquals("SUBMITTED", transaction(id).get("evidence_status"));
    }

    @Test
    void 분실_사유와_지우기는_상태에_반영되고_파일_기록은_남는다() throws Exception {
        long id = register(row(3, "10000003", "가게", 5000, null, "승인")).getFirst();
        String url = "/accounting/my/" + id;
        assertTrue(refused(staff, url + "/lost").contains("사유"));
        send(staff, url + "/lost", "reason", "세탁함");
        assertEquals("LOST", transaction(id).get("evidence_status"));
        attach(staff, id);
        assertEquals("SUBMITTED", transaction(id).get("evidence_status"));
        send(staff, "/accounting/my/evidences/" + evidenceOf(id) + "/remove", "reason", "흐림");
        assertEquals("LOST", transaction(id).get("evidence_status"));
        assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM evidences WHERE transaction_id = ? AND removed_at IS NOT NULL", Long.class, id));
    }

    @Test
    void 먼저_올린_영수증은_승인번호와_금액이_같으면_이어진다() throws Exception {
        String no = newEmployeeNo();
        assertTrue(early(staff, "03", "7,000", no).contains("등록되면"));
        long id = register(row(3, no, "가게", 7000, null, "승인")).getFirst();
        assertEquals("SUBMITTED", transaction(id).get("evidence_status"));
        assertEquals("AUTO", jdbc.queryForObject("SELECT match_type FROM evidences WHERE transaction_id = ?", String.class, id));

        // 승인번호가 없으면 잇지 않고 후보로만 보여준다
        assertTrue(early(staff, "08", "8100", "").contains("등록되면"));
        long second = register(row(9, newEmployeeNo(), "가게", 8100, null, "승인")).getFirst();
        assertEquals("NONE", transaction(second).get("evidence_status"));
        long candidate = jdbc.queryForObject("SELECT max(id) FROM evidences WHERE owner_id = ?", Long.class, idOf(staff));
        assertTrue(page(accountant, "/accounting/transactions/" + second).contains("value=\"" + candidate + "\""));
        send(accountant, "/accounting/transactions/" + second + "/link", "evidenceId", "" + candidate);
        assertEquals("SUBMITTED", transaction(second).get("evidence_status"));
        send(accountant, "/accounting/transactions/" + second + "/unlink", "evidenceId", "" + candidate);
        assertEquals("NONE", transaction(second).get("evidence_status"));
    }

    @Test
    void 공용카드는_담당자가_사용자를_정하고_영수증을_요청한다() throws Exception {
        last4 = last4.equals("1234") ? "4321" : "1234";
        newCard("SHARED", last4);
        long id = register(row(3, "10000005", "공용가게", 5000, null, "승인")).getFirst();
        assertNull(transaction(id).get("user_id"));
        String ids = "" + id;
        assertTrue(refused(accountant, "/accounting/evidences/request", "ids", ids).contains("사용자"));
        send(accountant, "/accounting/transactions/assign", "ids", ids, "userId", "" + idOf(other));
        assertTrue(send(accountant, "/accounting/evidences/request", "ids", ids, "message", "금요일까지요").startsWith("1건"));
        assertTrue(page(other, "/accounting/my").contains("금요일까지요"));
        assertTrue(page(other, "/").contains("제출 요청 1건"));

        assertTrue(refused(accountant, "/accounting/evidences/review", "ids", ids).contains("검토를 마칠 수 없습니다"));
        attach(other, id);
        assertTrue(!page(other, "/").contains("제출 요청"));
        send(accountant, "/accounting/transactions/" + id + "/supplement", "message", "품목이 안 보여요");
        assertTrue(page(other, "/accounting/my/" + id).contains("품목이 안 보여요"));
        attach(other, id);
        send(accountant, "/accounting/evidences/review", "ids", ids);
        assertTrue(flash(other, id, photo("files")).get("error").toString().contains("검토가 끝난"));
        assertEquals("UNKNOWN", transaction(id).get("proof_status"), "영수증이 있어도 적격증빙으로 정하지 않는다");
    }

    @Test
    void 계정과목은_최근_처리한_것을_추천하고_이미_정한_값은_바꾸지_않는다() throws Exception {
        String shop = "추천가게" + newEmployeeNo();
        long first = register(row(3, "10000006", shop, 5000, null, "승인")).getFirst();
        send(accountant, "/accounting/transactions/assign", "ids", "" + first, "accountName", "소모품비");
        long second = register(row(4, "10000007", shop, 6000, null, "승인")).getFirst();
        assertTrue(page(accountant, "/accounting/transactions?month=" + month).contains("추천: 소모품비"));
        assertNull(transaction(second).get("account_name"), "추천만 하고 저장하지 않는다");
        send(accountant, "/accounting/transactions/assign", "ids", "" + second, "ids", "" + first, "useSuggestion", "true");
        assertEquals("소모품비", transaction(second).get("account_name"));
        assertTrue(refused(accountant, "/accounting/transactions/assign", "ids", "" + first, "accountName", "없는계정").contains("목록"));
    }

    @Test
    void 검색_조건과_정렬이_이어지고_내역을_고치면_이력이_남는다() throws Exception {
        long id = register(row(3, "10000008", "찾을가게", 5000, null, "승인")).getFirst();
        String list = page(accountant, "/accounting/transactions?month=" + month + "&merchant=찾을&missingOnly=true&sort=AMOUNT&desc=false&hasVoucher=&documentStatus=");
        assertTrue(list.contains("찾을가게"));
        assertTrue(!page(accountant, "/accounting/transactions?month=" + month + "&hasVoucher=true").contains("찾을가게"));
        String version = transaction(id).get("version").toString();
        send(accountant, "/accounting/transactions/" + id, "version", version, "purpose", "사무용품", "supplyAmount", "4,546", "vatAmount", "454");
        assertEquals("MANUAL", transaction(id).get("vat_source"));
        assertTrue(refused(accountant, "/accounting/transactions/" + id, "version", version, "purpose", "늦은 수정").contains("다른 사람"));
        assertTrue(page(accountant, "/accounting/transactions/" + id).contains("사무용품"));
        // 처리 뒤 밖의 주소로 보내지 않는다
        var flash = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/accounting/transactions/assign")
                .param("ids", "" + id).param("returnTo", "https://example.com").with(user(accountant)).with(csrf())).andReturn();
        assertEquals("/accounting/transactions", flash.getResponse().getRedirectedUrl());
    }

    private String early(String who, String day, String amount, String approvalNo) throws Exception {
        Map<String, Object> flash = mvc.perform(multipart("/accounting/my/evidences").file(photo("file"))
                .param("usedOn", month + "-" + day).param("amount", amount).param("approvalNo", approvalNo).param("kind", "CARD_SLIP")
                .with(user(who)).with(csrf())).andReturn().getFlashMap();
        return String.valueOf(flash.get("message"));
    }
}