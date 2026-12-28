package com.company.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

/** 결재라인과 접수. 접수 권한과 결재라인은 모두에게 적용되므로, 동시에 도는 다른 테스트에 영향이 없게 DB 스키마를 따로 쓴다. */
@TestPropertySource(properties = {"spring.flyway.default-schema=receipt_test", "spring.datasource.hikari.schema=receipt_test"})
class ReceiptFlowTest extends FlowTestSupport {

    String first;
    String second;

    @BeforeEach
    void setReceivers() throws Exception {
        jdbc.update("DELETE FROM approval_line_approvers");
        first = newUser("일접수", "과장", "RECEIVER");
        second = newUser("이접수", "부장", "RECEIVER");
        saveLine("", "TRIP", ceo).andExpect(flash().attributeExists("message"));
    }

    @Test
    void 접수_권한이_있는_한_사람이_접수하면_사장님이_승인한다() throws Exception {
        long id = submitTrip(staff);
        assertThat(statusOf(id)).isEqualTo("RECEIVING");
        mvc.perform(approve(id, ceo, "CEO"));   // 접수 전에는 승인되지 않는다
        assertThat(statusOf(id)).isEqualTo("RECEIVING");

        String link = link(id);
        for (String who : new String[] {first, second}) {
            mvc.perform(get("/receipts").with(user(who))).andExpect(content().string(containsString(link)));
            mvc.perform(get("/documents/" + id).with(user(who))).andExpect(content().string(containsString("서명 그리고 접수")));
        }
        int version = version(id);
        receive(id, second);
        receive(id, version, first);    // 거의 동시에 다른 사람이 눌러도 한 번만 처리한다
        assertThat(received(id)).isOne();
        assertThat(statusOf(id)).isEqualTo("PENDING");
        mvc.perform(get("/receipts").with(user(first))).andExpect(content().string(containsString(link)));

        mvc.perform(approve(id, ceo, "CEO"));
        assertThat(statusOf(id)).isEqualTo("APPROVED");
        // 끝난 문서는 조회 조건에서 승인을 골라야 나온다
        mvc.perform(get("/receipts").with(user(first))).andExpect(content().string(not(containsString(link))));
        mvc.perform(get("/receipts?status=APPROVED").with(user(first))).andExpect(content().string(containsString(link)));
        checkPdf(pdf(id));
    }
    private void checkPdf(byte[] pdf) throws Exception {
        Path folder = Files.createDirectories(Path.of("build/pdf-check"));
        Files.write(folder.resolve("receipt.pdf"), pdf);
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(document.getNumberOfPages()).isOne();
            ImageIO.write(new PDFRenderer(document).renderImageWithDPI(0, 80), "png", folder.resolve("receipt-1.png").toFile());
            assertThat(new PDFTextStripper().getText(document)).contains("접수자", "대표").doesNotContain("신청자", "미승인");
        }
    }

    @Test
    void 접수_권한이_없으면_접수_화면을_볼_수도_접수할_수도_없다() throws Exception {
        long id = submitTrip(staff);
        for (String who : new String[] {other, admin}) {
            mvc.perform(get("/receipts").with(user(who))).andExpect(status().isForbidden());
            mvc.perform(get("/documents").with(user(who))).andExpect(content().string(not(containsString("href=\"/receipts\""))));
            mvc.perform(get("/documents/" + id).with(user(who))).andExpect(status().isNotFound());
            receive(id, who).andExpect(status().isForbidden());
        }
        receive(id, staff).andExpect(status().isForbidden());
        assertThat(received(id)).isZero();

        long draft = save(staff, "trip", trip());
        mvc.perform(get("/documents/" + draft).with(user(first))).andExpect(status().isNotFound());

        // 관리 화면에서 권한을 주면 다시 로그인하지 않아도 바로 보인다
        mvc.perform(post("/admin/users/" + idOf(other)).with(user(admin).roles("ADMIN")).with(csrf())
                .param("name", "이예시").param("roles", "STAFF", "RECEIVER").param("enabled", "true"));
        mvc.perform(get("/receipts").with(user(other))).andExpect(status().isOk())
                .andExpect(content().string(containsString(link(id))));

        mvc.perform(get("/admin/lines").with(user(staff))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/lines").with(user(staff)).with(csrf())).andExpect(status().isForbidden());
        saveLine("/trip", "TRIP", other).andExpect(flash().attributeExists("error"));   // 사장님이 아니다
        saveLine("", "TRIP", ceo).andExpect(flash().attributeExists("error"));          // 이미 등록했다
    }

    @Test
    void 접수자가_반려하거나_신청자가_회수하면_처음부터_다시_접수한다() throws Exception {
        long id = submitTrip(staff);
        mvc.perform(post("/receipts/" + id + "/reject").with(user(second)).with(csrf())
                .param("version", "" + version(id)).param("reason", "일정을 확인해주세요"));
        assertThat(statusOf(id)).isEqualTo("REJECTED");
        mvc.perform(get("/documents/" + id).with(user(staff))).andExpect(content().string(containsString("일정을 확인해주세요")))
                .andExpect(content().string(containsString("<span>반려</span>")));
        mvc.perform(get("/receipts?status=REJECTED").with(user(first)))
                .andExpect(content().string(containsString(link(id))));

        mvc.perform(form(staff, "trip", "submit", with(trip(), "id", "" + id, "version", "" + version(id))));
        assertThat(statusOf(id)).isEqualTo("RECEIVING");
        receive(id, first);
        assertThat(received(id)).isOne();
        mvc.perform(post("/documents/" + id + "/recall").with(user(staff)).with(csrf()));
        assertThat(statusOf(id)).isEqualTo("DRAFT");
    }

    @Test
    void 서명이_없으면_접수되지_않고_내_문서도_내가_접수할_수_있다() throws Exception {
        long id = submitTrip(staff);
        mvc.perform(post("/receipts/" + id + "/receive").with(user(first)).with(csrf()).param("version", "" + version(id)));
        assertThat(received(id)).isZero();

        long own = submitTrip(first);
        mvc.perform(get("/receipts").with(user(first))).andExpect(content().string(containsString(link(own))));
        receive(own, first).andExpect(flash().attributeExists("message"));
        assertThat(statusOf(own)).isEqualTo("PENDING");
    }

    @Test
    void 접수할_문서는_작성일과_건수에_상관없이_모두_보인다() throws Exception {
        long oldest = submitTrip(staff);
        for (int i = 0; i < 21; i++) {
            submitTrip(staff);
        }
        String future = "/receipts?from=2999-01-01&to=2999-12-31";
        mvc.perform(get("/receipts").with(user(first))).andExpect(content().string(containsString("href=\"/receipts?id=" + oldest + "&amp;")));
        mvc.perform(get(future).with(user(first))).andExpect(content().string(containsString("href=\"/receipts?id=" + oldest + "&amp;")));
        // 접수한 문서에는 작성일 조건이 그대로 적용된다
        receive(oldest, first);
        mvc.perform(get("/receipts?q=" + docNo(oldest)).with(user(first))).andExpect(content().string(containsString(link(oldest))));
        mvc.perform(get(future).with(user(first))).andExpect(content().string(not(containsString(link(oldest)))));
    }

    @Test
    void 결재라인은_목록에서_등록하고_고치고_지운다() throws Exception {
        String list = "/admin/lines";
        mvc.perform(get(list).with(user(admin).roles("ADMIN"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("결재라인 등록")))
                .andExpect(content().string(containsString("사장님 승인: 김대표")))
                .andExpect(content().string(not(containsString("접수자"))))
                .andExpect(content().string(not(containsString("href=\"/admin/lines/leave\""))));
        mvc.perform(get(list + "/new").with(user(admin).roles("ADMIN"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"leave\"")))
                .andExpect(content().string(not(containsString("value=\"trip\""))));
        saveLine("", "LEAVE", ceo).andExpect(flash().attributeExists("message"));
        mvc.perform(get(list).with(user(admin).roles("ADMIN")))
                .andExpect(content().string(containsString("href=\"/admin/lines/leave\"")));

        saveLine("/trip", "TRIP", null).andExpect(flash().attributeExists("message"));
        mvc.perform(post(list + "/trip/delete").with(user(admin).roles("ADMIN")).with(csrf()));
        assertThat(jdbc.queryForList("SELECT doc_type FROM approval_line_approvers", String.class)).containsExactly("LEAVE");
        // 등록하지 않은 신청서도 접수한 뒤 사장님에게 간다
        long id = submitTrip(staff);
        receive(id, first);
        assertThat(statusOf(id)).isEqualTo("PENDING");
    }

    @Test
    void 결재라인에서_정한_사장님만_승인한다() throws Exception {
        String otherCeo = newUser("최대표", "공동대표", "CEO");
        long id = submitTrip(staff);
        receive(id, first);

        String link = "href=\"/documents/" + id + "\"";
        mvc.perform(get("/approvals").with(user(ceo).roles("CEO"))).andExpect(content().string(containsString(link)));
        mvc.perform(get("/approvals").with(user(otherCeo).roles("CEO"))).andExpect(content().string(not(containsString(link))));
        mvc.perform(get("/documents/" + id).with(user(otherCeo).roles("CEO"))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("sign-form"))));
        mvc.perform(approve(id, otherCeo, "CEO")).andExpect(flash().attributeExists("error"));
        assertThat(statusOf(id)).isEqualTo("PENDING");
        mvc.perform(approve(id, ceo, "CEO"));
        assertThat(statusOf(id)).isEqualTo("APPROVED");
    }

    @Test
    void 사장님_승인이_없으면_접수로_끝나고_접수할_사람이_없으면_사장님에게_간다() throws Exception {
        saveLine("/trip", "TRIP", null).andExpect(flash().attributeExists("message"));
        mvc.perform(get("/admin/lines").with(user(admin).roles("ADMIN")))
                .andExpect(content().string(containsString("없음 (접수하면 끝납니다)")));
        mvc.perform(get("/admin/lines/trip").with(user(admin).roles("ADMIN")))
                .andExpect(content().string(containsString("value=\"0\" selected=\"selected\"")));

        long id = submitTrip(staff);
        receive(id, first);
        assertThat(statusOf(id)).isEqualTo("APPROVED");
        byte[] pdf = pdf(id);
        Files.write(Files.createDirectories(Path.of("build/pdf-check")).resolve("receipt-only.pdf"), pdf);
        try (PDDocument document = Loader.loadPDF(pdf)) {
            ImageIO.write(new PDFRenderer(document).renderImageWithDPI(0, 80), "png", Path.of("build/pdf-check/receipt-only.png").toFile());
            assertThat(new PDFTextStripper().getText(document)).contains("접수자").doesNotContain("대표", "미승인");
        }
        mvc.perform(get("/receipts?status=APPROVED").with(user(first))).andExpect(content().string(containsString(link(id))));

        // 본인 문서를 본인이 접수하면 스스로 결재를 끝내지 못하게 사장님이 승인한다
        long own = submitTrip(first);
        receive(own, first);
        assertThat(statusOf(own)).isEqualTo("PENDING");
        mvc.perform(approve(own, ceo, "CEO"));
        assertThat(statusOf(own)).isEqualTo("APPROVED");

        // 접수 권한이 있는 사람이 없으면 접수를 건너뛰고 사장님에게 간다
        jdbc.update("DELETE FROM user_roles WHERE role = 'RECEIVER'");
        assertThat(statusOf(submitTrip(staff))).isEqualTo("PENDING");
        jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?::bigint, 'RECEIVER')", idOf(first));

        // 반려도 전과 같이 된다
        long rejected = submitTrip(staff);
        mvc.perform(post("/receipts/" + rejected + "/reject").with(user(first)).with(csrf())
                .param("version", "" + version(rejected)).param("reason", "다시 써주세요"));
        assertThat(statusOf(rejected)).isEqualTo("REJECTED");
        mvc.perform(get("/documents/" + rejected).with(user(staff))).andExpect(status().isOk());
    }

    @Test
    void 접수_화면에서_고른_문서를_종이와_신청서로_보여준다() throws Exception {
        long id = submitTrip(staff);
        mvc.perform(get("/receipts?id=" + id).with(user(first))).andExpect(status().isOk())
                .andExpect(content().string(containsString("입력전환")))
                .andExpect(content().string(containsString("/receipts/" + id + "/receive")))
                .andExpect(content().string(containsString("/receipts/" + id + "/reject")))
                .andExpect(content().string(containsString("name=\"destination\" value=\"부산광역시\"")));
        // 접수한 뒤에는 보기만 한다
        receive(id, second);
        mvc.perform(get("/receipts?id=" + id).with(user(first))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/receipts/" + id + "/receive"))));

        mvc.perform(get("/receipts?q=없는말").with(user(first))).andExpect(content().string(not(containsString(link(id)))));
        mvc.perform(get("/receipts?type=trip&q=홍길동").with(user(first))).andExpect(content().string(containsString(link(id))));

        // 다른 종류의 입력칸도 읽기 화면에서 열린다
        for (String[] each : new String[][] {{"LEAVE", "leave"}, {"TRANSFER", "transfer"}}) {
            saveLine("", each[0], ceo);
            long doc = submit(staff, each[1], each[1].equals("leave") ? leave("ANNUAL", "2027-01-11", "2027-01-12") : transfer("5000", "5000"));
            mvc.perform(get("/receipts?id=" + doc).with(user(first))).andExpect(status().isOk());
        }
    }

    private String link(long id) {
        return "href=\"/receipts?id=" + id + "&amp;";
    }

    private ResultActions receive(long id, String who) throws Exception {
        return receive(id, version(id), who);
    }

    private ResultActions receive(long id, int version, String who) throws Exception {
        return mvc.perform(post("/receipts/" + id + "/receive").with(user(who)).with(csrf())
                .param("version", "" + version).param("signature", signature(Color.BLUE)));
    }

    private ResultActions saveLine(String path, String type, String approver) throws Exception {
        return mvc.perform(post("/admin/lines" + path).with(user(admin).roles("ADMIN")).with(csrf())
                .param("type", type.toLowerCase()).param("approverId", approver == null ? "0" : idOf(approver)));
    }

    private String idOf(String loginId) {
        return jdbc.queryForObject("SELECT id::text FROM users WHERE login_id = ?", String.class, loginId);
    }

    private int received(long id) {
        return jdbc.queryForObject("SELECT count(*) FROM document_receipts WHERE document_id = ? AND received_at IS NOT NULL",
                Integer.class, id);
    }
}
