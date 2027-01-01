package com.company.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** 권한과 상신 규칙. */
class SubmitFlowTest extends FlowTestSupport {

    @Test
    void 다른_직원의_문서와_사진과_PDF는_열리지_않는다() throws Exception {
        long id = submitTripWithPhotos(staff, 1);
        long photo = jdbc.queryForObject("SELECT id FROM attachments WHERE document_id = ?", Long.class, id);

        for (String path : List.of("", "/pdf", "/photos/" + photo)) {
            mvc.perform(get("/documents/" + id + path).with(user(staff))).andExpect(status().isOk());
            mvc.perform(get("/documents/" + id + path).with(user(other))).andExpect(status().isNotFound());
            mvc.perform(get("/documents/" + id + path).with(user(admin).roles("ADMIN"))).andExpect(status().isNotFound());
        }
        mvc.perform(post("/documents/" + id + "/recall").with(user(other)).with(csrf())).andExpect(status().isNotFound());
        assertThat(statusOf(id)).isEqualTo("PENDING");
    }

    @Test
    void 직원과_관리자가_승인_요청을_직접_보내도_막힌다() throws Exception {
        long id = submitTrip(staff);
        for (String who : List.of(staff, admin)) {
            mvc.perform(approve(id, who, "STAFF", "ADMIN")).andExpect(status().isForbidden());
            // 세션의 권한이 잘못되어 있어도 DB의 권한으로 막는다
            mvc.perform(approve(id, who, "CEO")).andExpect(status().isForbidden());
        }
        assertThat(statusOf(id)).isEqualTo("PENDING");
    }

    @Test
    void 로그인한_뒤에_바뀐_권한이_다시_로그인하지_않아도_적용된다() throws Exception {
        // 세션에는 STAFF만 있고 DB에는 CEO, ADMIN 권한이 있는 상태
        mvc.perform(get("/approvals").with(user(ceo).roles("STAFF"))).andExpect(status().isOk());
        mvc.perform(get("/admin").with(user(admin).roles("STAFF"))).andExpect(status().isOk());

        // 반대로 DB에서 권한을 빼면 세션에 남아 있어도 막힌다
        jdbc.update("UPDATE user_roles SET role = 'STAFF' WHERE user_id = (SELECT id FROM users WHERE login_id = ?)", ceo);
        mvc.perform(get("/approvals").with(user(ceo).roles("CEO"))).andExpect(status().isForbidden());

        // 로그인하지 않았으면 로그인 화면으로 보낸다
        mvc.perform(get("/approvals")).andExpect(status().is3xxRedirection());
    }

    @Test
    void 임시저장한_문서는_사장님에게도_보이지_않는다() throws Exception {
        long id = save(staff, "trip", "destination", "부산");
        mvc.perform(get("/documents/" + id).with(user(ceo).roles("CEO"))).andExpect(status().isNotFound());
        mvc.perform(get("/documents/" + id).with(user(staff))).andExpect(status().isOk());
    }

    @Test
    void 필수_칸이_비어도_임시저장은_되고_상신은_안_된다() throws Exception {
        for (String type : List.of("trip", "leave", "purchase", "payment", "transfer")) {
            long id = save(staff, type);
            mvc.perform(get("/documents/" + type + "/" + id + "/edit").with(user(staff))).andExpect(status().isOk());
            mvc.perform(form(staff, type, "submit", "id", "" + id)).andExpect(status().isOk());
            assertThat(statusOf(id)).isEqualTo("DRAFT");
        }
    }

    @Test
    void 차변과_대변이_1원이라도_다르면_상신되지_않는다() throws Exception {
        long before = count(staff);
        mvc.perform(form(staff, "transfer", "submit", transfer("10,011,261", "10,011,260")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("차변과 대변 합계가 달라 올릴 수 없습니다.")));
        assertThat(count(staff)).isEqualTo(before);

        long id = submit(staff, "transfer", transfer("10,011,261", "10,011,261"));
        assertThat(totalOf(id)).isEqualTo(10_011_261L);
    }

    @Test
    void 화면에서_합계를_조작해도_서버가_계산한_값으로_저장된다() throws Exception {
        long id = submit(staff, "purchase", "reason", "교체", "total", "1", "totalAmount", "1",
                "items[0].itemName", "모니터", "items[0].quantity", "2", "items[0].unitPrice", "250,000",
                "items[0].amount", "1");
        assertThat(totalOf(id)).isEqualTo(500_000L);
    }

    @Test
    void 동시에_올려도_문서번호가_겹치지_않는다() throws Exception {
        List<Callable<Long>> tasks = IntStream.range(0, 12)
                .<Callable<Long>>mapToObj(i -> () -> submitTrip(i % 2 == 0 ? staff : other)).toList();
        List<String> numbers = new ArrayList<>();
        var pool = Executors.newFixedThreadPool(6);
        try {
            for (var result : pool.invokeAll(tasks)) {
                numbers.add(docNo(result.get()));
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(numbers).doesNotHaveDuplicates().allMatch(no -> no.matches("출장-2027-\\d{3,}"));
    }

    private long totalOf(long id) {
        return jdbc.queryForObject("SELECT total_amount FROM documents WHERE id = ?", Long.class, id);
    }
}
