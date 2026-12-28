package com.company.approval;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;

class HomeTest extends FlowTestSupport {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Test
    void 직원은_본인의_상신_문서와_작성중_건수를_본다() throws Exception {
        long submitted = submitTrip(staff);
        long draft = save(staff, "trip", trip());
        long otherSubmitted = submitTrip(other);

        mvc.perform(get("/").with(user(staff)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("draftCount", 1L))
                .andExpect(model().attribute("rejectedCount", 0L))
                .andExpect(content().string(not(containsString(documentLink(submitted)))))   // 최근 문서 목록은 숨겨 두었다
                .andExpect(content().string(not(containsString(documentLink(draft)))))
                .andExpect(content().string(not(containsString(documentLink(otherSubmitted)))))
                .andExpect(content().string(containsString("href=\"/documents?status=DRAFT\"")))
                .andExpect(content().string(not(containsString("/new\""))))   // 문서 작성은 공통 메뉴의 목록에서 한다
                .andExpect(content().string(not(containsString("href=\"/approvals\""))))
                .andExpect(content().string(not(containsString("href=\"/receipts\""))))
                .andExpect(content().string(not(containsString("href=\"/admin/accounts\""))));
        mvc.perform(get("/approvals").with(user(staff))).andExpect(status().isForbidden());
        mvc.perform(get("/receipts").with(user(staff))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/accounts").with(user(staff))).andExpect(status().isForbidden());
    }

    @Test
    void 여러_권한을_가진_사람은_접수함과_본인에게_배정된_결재함을_함께_본다() throws Exception {
        long assigned = submitTrip(staff);
        long assignedElsewhere = submitTrip(other);
        long ownDraft = save(ceo, "trip", trip());
        jdbc.update("UPDATE documents SET approver_id = (SELECT id FROM users WHERE login_id = ?) WHERE id = ?",
                ceo, assigned);
        jdbc.update("UPDATE documents SET approver_id = (SELECT id FROM users WHERE login_id = ?) WHERE id = ?",
                other, assignedElsewhere);
        jdbc.update("INSERT INTO user_roles SELECT id, 'RECEIVER' FROM users WHERE login_id = ?", ceo);
        jdbc.update("INSERT INTO user_roles SELECT id, 'ADMIN' FROM users WHERE login_id = ?", ceo);
        long receiving = submitTrip(staff);

        mvc.perform(get("/").with(user(ceo)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("draftCount", 1L))
                .andExpect(content().string(containsString("href=\"/approvals\"")))
                .andExpect(content().string(containsString("href=\"/receipts\"")))
                .andExpect(content().string(not(containsString("최근 접수 대기"))))
                .andExpect(content().string(not(containsString("최근 결재 요청"))))
                .andExpect(content().string(not(containsString("내 문서 최근 결재 현황"))))
                .andExpect(content().string(containsString("href=\"/admin/accounts\"")))
                .andExpect(content().string(containsString("href=\"/documents/mine?status=DRAFT\"")));

        // 결재함에는 본인에게 배정된 문서만, 접수함에는 접수할 문서가 나온다
        mvc.perform(get("/approvals").with(user(ceo))).andExpect(status().isOk())
                .andExpect(content().string(containsString(documentLink(assigned))))
                .andExpect(content().string(not(containsString(documentLink(assignedElsewhere)))));
        mvc.perform(get("/receipts").with(user(ceo))).andExpect(status().isOk())
                .andExpect(content().string(containsString("/receipts?id=" + receiving)));
        mvc.perform(get("/documents/mine").with(user(ceo)).param("status", "DRAFT"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalCount", 1L))
                .andExpect(content().string(containsString(documentLink(ownDraft))))
                .andExpect(content().string(not(containsString(documentLink(assigned)))));
        mvc.perform(get("/documents").with(user(ceo)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("allDocuments", true));
    }

    @Test
    void 이번_달_상신_건수는_본인_문서를_한국_시간의_달로_센다() throws Exception {
        YearMonth thisMonth = YearMonth.now(SEOUL);
        long current = submitTrip(staff);
        long previous = submitTrip(staff);
        save(staff, "trip", trip());
        submitTrip(other);
        // 이번 달 1일 0시(한국)는 UTC로 지난달이다. 이번 달로 세야 한다
        submittedAt(current, thisMonth.atDay(1).atStartOfDay(SEOUL));
        submittedAt(previous, thisMonth.atDay(1).atStartOfDay(SEOUL).minusSeconds(1));

        mvc.perform(get("/").with(user(staff))).andExpect(status().isOk())
                .andExpect(model().attribute("thisMonthCount", 1L))
                .andExpect(model().attribute("progressCount", 2L));
    }

    private void submittedAt(long id, ZonedDateTime time) {
        jdbc.update("UPDATE documents SET submitted_at = ? WHERE id = ?", time.toOffsetDateTime(), id);
    }

    private String documentLink(long id) {
        return "href=\"/documents/" + id + "\"";
    }
}
