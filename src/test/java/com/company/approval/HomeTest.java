package com.company.approval;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.company.approval.document.DocumentService;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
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
                .andExpect(content().string(containsString(documentLink(submitted))))
                .andExpect(content().string(not(containsString(documentLink(draft)))))
                .andExpect(content().string(not(containsString(documentLink(otherSubmitted)))))
                .andExpect(content().string(containsString("href=\"/documents?status=DRAFT\"")))
                .andExpect(content().string(containsString("href=\"/documents/leave/new\"")))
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
                .andExpect(content().string(containsString(documentLink(assigned))))
                .andExpect(content().string(not(containsString(documentLink(assignedElsewhere)))))
                .andExpect(content().string(containsString("href=\"/receipts?id=" + receiving + "\"")))
                .andExpect(content().string(containsString("href=\"/admin/accounts\"")))
                .andExpect(content().string(containsString("href=\"/documents/mine?status=DRAFT\"")));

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
    void 월별_상신_건수는_본인_문서를_한국_시간의_달로_센다() throws Exception {
        YearMonth thisMonth = YearMonth.now(SEOUL);
        long current = submitTrip(staff);
        long previous = submitTrip(staff);
        long tooOld = submitTrip(staff);
        save(staff, "trip", trip());
        submitTrip(other);
        // 이번 달 1일 0시(한국)는 UTC로 지난달이다. 이번 달로 세야 한다
        submittedAt(current, thisMonth.atDay(1).atStartOfDay(SEOUL));
        submittedAt(previous, thisMonth.atDay(1).atStartOfDay(SEOUL).minusSeconds(1));
        submittedAt(tooOld, thisMonth.minusMonths(11).atDay(1).atStartOfDay(SEOUL).minusSeconds(1));

        var values = mvc.perform(get("/").with(user(staff))).andExpect(status().isOk())
                .andExpect(model().attribute("thisMonthCount", 1L))
                .andExpect(model().attribute("progressCount", 3L))
                .andReturn().getModelAndView().getModel();
        List<?> monthly = (List<?>) values.get("monthly");
        assertEquals(12, monthly.size());
        assertEquals(new DocumentService.MonthlyTotal(thisMonth, 1), monthly.get(11));
        assertEquals(new DocumentService.MonthlyTotal(thisMonth.minusMonths(1), 1), monthly.get(10));
        assertEquals(new DocumentService.MonthlyTotal(thisMonth.minusMonths(11), 0), monthly.get(0));
    }

    private void submittedAt(long id, ZonedDateTime time) {
        jdbc.update("UPDATE documents SET submitted_at = ? WHERE id = ?", time.toOffsetDateTime(), id);
    }

    private String documentLink(long id) {
        return "href=\"/documents/" + id + "\"";
    }
}
