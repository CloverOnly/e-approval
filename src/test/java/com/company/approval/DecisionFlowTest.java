package com.company.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.company.approval.common.Hashes;
import java.awt.Color;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

/** 회수, 승인, 반려 규칙. */
class DecisionFlowTest extends FlowTestSupport {

    @Test
    void 회수하거나_고친_문서는_예전_화면에서_승인되지_않는다() throws Exception {
        long id = submitTrip(staff);
        int seen = version(id);
        String number = docNo(id);

        mvc.perform(post("/documents/" + id + "/recall").with(user(staff)).with(csrf()));
        mvc.perform(approve(id, seen, ceo, "CEO"));
        assertThat(statusOf(id)).isEqualTo("DRAFT");

        mvc.perform(form(staff, "trip", "submit", with(trip(), "id", "" + id, "version", "" + version(id))))
                .andExpect(status().is3xxRedirection());
        mvc.perform(approve(id, seen, ceo, "CEO"));
        assertThat(statusOf(id)).isEqualTo("PENDING");
        assertThat(docNo(id)).isEqualTo(number);
    }

    @Test
    void 승인을_두_번_눌러도_한_번만_처리된다() throws Exception {
        long id = submitTrip(staff);
        int seen = version(id);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Object> click = () -> mvc.perform(approve(id, seen, ceo, "CEO"));
            for (var result : pool.invokeAll(List.of(click, click))) {
                result.get();
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(statusOf(id)).isEqualTo("APPROVED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM approvals WHERE document_id = ?", Integer.class, id)).isOne();
    }

    @Test
    void 서명이_없으면_승인되지_않는다() throws Exception {
        long id = submitTrip(staff);
        mvc.perform(post("/approvals/" + id + "/approve").with(user(ceo).roles("CEO")).with(csrf())
                .param("version", "" + version(id)));
        assertThat(statusOf(id)).isEqualTo("PENDING");
    }

    @Test
    void 승인된_문서는_고치거나_회수할_수_없고_복사만_된다() throws Exception {
        long id = submitTripWithPhotos(staff, 1);
        mvc.perform(approve(id, ceo, "CEO"));
        int version = version(id);

        mvc.perform(form(staff, "trip", "save", with(trip(), "id", "" + id, "version", "" + version)));
        mvc.perform(form(staff, "trip", "submit", with(trip(), "id", "" + id, "version", "" + version)));
        mvc.perform(post("/documents/" + id + "/recall").with(user(staff)).with(csrf()));
        mvc.perform(reject(id, "취소"));
        assertThat(statusOf(id)).isEqualTo("APPROVED");
        assertThat(version(id)).isEqualTo(version);

        String location = mvc.perform(post("/documents/" + id + "/copy").with(user(staff)).with(csrf()))
                .andReturn().getResponse().getRedirectedUrl();
        long copy = Long.parseLong(location.replaceAll("\\D", ""));
        assertThat(copy).isNotEqualTo(id);
        assertThat(statusOf(copy)).isEqualTo("DRAFT");
        assertThat(docNo(copy)).isNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM attachments WHERE document_id = ?", Integer.class, copy)).isOne();
    }

    @Test
    void 반려에는_사유가_필요하고_고쳐서_같은_번호로_다시_올린다() throws Exception {
        long id = submitTrip(staff);
        String number = docNo(id);
        mvc.perform(reject(id, "  "));
        assertThat(statusOf(id)).isEqualTo("PENDING");
        mvc.perform(reject(id, "날짜를 확인해주세요"));
        assertThat(statusOf(id)).isEqualTo("REJECTED");
        mvc.perform(get("/documents/" + id).with(user(staff)))
                .andExpect(content().string(containsString("날짜를 확인해주세요")));

        mvc.perform(form(staff, "trip", "submit", with(trip(), "id", "" + id, "version", "" + version(id))));
        assertThat(statusOf(id)).isEqualTo("PENDING");
        assertThat(docNo(id)).isEqualTo(number);
    }

    @Test
    void 서명을_바꿔도_승인된_PDF는_바뀌지_않는다() throws Exception {
        long id = submitTrip(staff);
        mvc.perform(approve(id, ceo, "CEO"));
        byte[] before = pdf(id);
        mvc.perform(post("/profile/signature").with(user(ceo).roles("CEO")).with(csrf())
                .param("signature", signature(Color.RED)));

        assertThat(pdf(id)).isEqualTo(before);
        assertThat(Hashes.sha256(before)).isEqualTo(
                jdbc.queryForObject("SELECT pdf_sha256 FROM approvals WHERE document_id = ?", String.class, id));
    }
}
