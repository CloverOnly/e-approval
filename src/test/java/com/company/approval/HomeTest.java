package com.company.approval;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class HomeTest extends FlowTestSupport {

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

    private String documentLink(long id) {
        return "href=\"/documents/" + id + "\"";
    }
}
