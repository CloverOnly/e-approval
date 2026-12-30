package com.company.approval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.company.approval.settlement.ReconcileSearch;
import com.company.approval.settlement.SettlementService;
import com.company.approval.settlement.VoucherMatch;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;

/** 월 지출 정산의 거래내역 대조. */
class SettlementTest extends CardTestSupport {

    private static final String URL = "/admin/accounts?view=settlement";

    @Autowired SettlementService settlementService;

    @Test
    void 상신한_출금전표가_있는_거래와_없는_거래를_나눈다() throws Exception {
        List<Long> ids = register(row(3, "1", "가나문구", 11_000, null, "승인"), row(4, "2", "다라식당", 22_000, null, "승인"),
                row(5, "3", "마바마트", 33_000, null, "승인"));
        long voucher = payment("submit", 10, "가나문구 볼펜", 11_000);
        payment("save", 10, "다라식당", 22_000);
        payment("submit", 10, "마바마트", 33_001);

        assertEquals(Map.of(ids.get(0), VoucherMatch.MATCHED, ids.get(1), VoucherMatch.MISSING, ids.get(2), VoucherMatch.MISSING),
                matches(search()), "작성 중인 전표와 금액이 다른 전표는 짝이 아니다");

        String all = page(accountant, url());
        assertTrue(all.contains("href=\"/documents/" + voucher + "\""));
        String missing = page(accountant, url() + "&match=MISSING");
        assertFalse(missing.contains("가나문구"));
        assertTrue(missing.contains("다라식당") && missing.contains("마바마트") && missing.contains("55,000원"));

        jdbc.update("UPDATE documents SET status = 'REJECTED' WHERE id = ?", voucher);
        assertEquals(VoucherMatch.MISSING, matches(search()).get(ids.get(0)), "반려된 전표는 없는 것으로 본다");
    }

    @Test
    void 전표_한_줄은_거래_한_건에만_쓰고_적요가_맞는_거래를_먼저_고른다() throws Exception {
        List<Long> ids = register(row(3, "1", "커피집", 4_500, null, "승인"), row(9, "2", "빵집", 4_500, null, "승인"));
        payment("submit", 9, "커피집", 4_500);
        assertEquals(Map.of(ids.get(0), VoucherMatch.MATCHED, ids.get(1), VoucherMatch.MISSING), matches(search()));

        payment("submit", 9, null, 4_500);
        assertEquals(Map.of(ids.get(0), VoucherMatch.MATCHED, ids.get(1), VoucherMatch.MATCHED), matches(search()));
    }

    @Test
    void 작성일이_사용일에서_멀면_금액이_같아도_짝이_아니다() throws Exception {
        List<Long> ids = register(row(10, "1", "이른전표", 5_100, null, "승인"), row(10, "2", "경계전표", 5_200, null, "승인"));
        payment("submit", 6, "이른전표", 5_100);
        payment("submit", 7, "경계전표", 5_200);
        assertEquals(Map.of(ids.get(0), VoucherMatch.MISSING, ids.get(1), VoucherMatch.MATCHED), matches(search()));
    }

    @Test
    void 취소한_거래는_빼고_부분취소는_남은_금액으로_비교한다() throws Exception {
        List<Long> ids = register(row(2, "33330001", "전부취소", 10_000, null, "승인"), row(2, "33330002", "일부취소", 10_000, null, "승인"),
                row(6, "33330001", "전부취소", 10_000, null, "취소"), row(6, "33330002", "일부취소", -3_000, null, "승인"));
        payment("submit", 6, "일부취소", 7_000);
        assertEquals(Map.of(ids.get(0), VoucherMatch.CANCELED, ids.get(1), VoucherMatch.MATCHED,
                ids.get(2), VoucherMatch.CANCELED, ids.get(3), VoucherMatch.CANCELED), matches(search()));
    }

    @Test
    void 카드_담당자와_사용일과_영수증으로_조회한다() throws Exception {
        List<Long> ids = register(row(3, "1", "첫가게", 1_000, null, "승인"), row(20, "2", "둘째가게", 2_000, null, "승인"));
        String holder = "담당" + last4;
        String second = "다른" + last4;
        jdbc.update("UPDATE corporate_cards SET card_name = ? WHERE id = ?", holder, cardId);
        long secondCard = newCard("PERSONAL", last4.equals("0000") ? "0001" : "0000");
        jdbc.update("UPDATE corporate_cards SET card_name = ? WHERE id = ?", second, secondCard);
        jdbc.update("UPDATE card_transactions SET card_id = ? WHERE id = ?", secondCard, ids.get(1));
        attach(staff, ids.get(0));

        ReconcileSearch byHolder = search();
        byHolder.setHolder(holder);
        assertEquals(List.of(ids.get(0)), List.copyOf(matches(byHolder).keySet()));
        ReconcileSearch byDay = search();
        byDay.setFrom(LocalDate.parse(month + "-20"));
        byDay.setTo(LocalDate.parse(month + "-20"));
        assertEquals(List.of(ids.get(1)), List.copyOf(matches(byDay).keySet()));

        String with = page(accountant, url() + "&holder=&receipt=true&match=");
        assertTrue(with.contains("첫가게") && !with.contains("둘째가게"));
        String without = page(accountant, url() + "&receipt=false");
        assertTrue(without.contains("둘째가게") && !without.contains("첫가게"));
        assertTrue(with.contains("<option value=\"" + holder + "\">") && with.contains("<option value=\"" + second + "\">"), "카드 담당자가 고르는 목록에 있다");
        assertTrue(with.contains("<td>" + holder + "</td>"), "거래내역에 카드 담당자가 보인다");
        page(accountant, URL + "&from=&to=");
        page(accountant, URL + "&from=잘못&match=없는값");
    }

    @Test
    void 카드_거래는_회계_담당자에게만_보인다() throws Exception {
        register(row(3, "1", "비밀가게", 1_000, null, "승인"));
        String view = page(admin, url());
        assertTrue(view.contains("회계 권한이 있는 사람만") && !view.contains("비밀가게"));
        assertEquals(403, statusCode(staff, URL));
        assertThrows(AccessDeniedException.class, () -> settlementService.reconcile(admin, search()));
        assertTrue(page(accountant, "/accounting/transactions").contains("view=settlement"), "회계 담당자의 메뉴에도 있다");
        assertTrue(page(admin, "/admin/accounts").contains("새 계정과목"), "계정과목 화면은 그대로다");
    }

    private String url() {
        return URL + "&from=" + search().getFrom() + "&to=" + search().getTo();
    }

    private ReconcileSearch search() {
        ReconcileSearch search = new ReconcileSearch();
        search.setFrom(LocalDate.parse(month + "-01"));
        search.setTo(search.getFrom().plusMonths(1).minusDays(1));
        return search;
    }

    private Map<Long, VoucherMatch> matches(ReconcileSearch search) {
        return settlementService.reconcile(accountant, search).rows().stream()
                .filter(r -> r.transaction().cardLabel().startsWith(issuer))
                .collect(Collectors.toMap(r -> r.transaction().id(), SettlementService.Row::match));
    }

    private long payment(String action, int day, String description, long amount) throws Exception {
        String[] line = {"lines[0].accountName", "소모품비", "lines[0].amount", "" + amount,
                "lines[0].description", description == null ? "" : description};
        long id = action.equals("submit") ? submit(staff, "payment", line) : save(staff, "payment", line);
        jdbc.update("UPDATE documents SET written_on = ? WHERE id = ?", LocalDate.parse("%s-%02d".formatted(month, day)), id);
        return id;
    }
}
