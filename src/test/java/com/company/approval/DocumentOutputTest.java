package com.company.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.company.approval.document.DocumentStatus;
import java.awt.Color;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/** 휴가 계산, 사진, PDF, 화면. */
class DocumentOutputTest extends FlowTestSupport {

    // ---------- 휴가 ----------

    @Test
    void 휴가는_주말과_공휴일을_빼고_승인된_만큼만_사용으로_센다() throws Exception {
        jdbc.update("INSERT INTO holidays VALUES ('2031-01-01', '새해') ON CONFLICT DO NOTHING");
        // 2030-12-31(화) ~ 2031-01-06(월): 7일 중 주말 이틀과 새해를 뺀다
        long first = submit(staff, "leave", leave("ANNUAL", "2030-12-31", "2031-01-06"));
        assertThat(days(first)).isEqualTo("4.0");

        long second = submit(staff, "leave", leave("ANNUAL", "2030-12-30", "2030-12-30"));
        assertThat(used(second)).isEqualTo("0.0");
        mvc.perform(get("/documents/" + second).with(user(ceo).roles("CEO")))
                .andExpect(content().string(containsString("다른 연차 신청이 4일")));

        int seen = version(first);
        mvc.perform(approve(first, seen, ceo, "CEO"));
        mvc.perform(approve(first, seen, ceo, "CEO"));
        long half = submit(staff, "leave", leave("AM_HALF", "2030-12-27", "2030-12-27"));
        assertThat(days(half)).isEqualTo("0.5");
        assertThat(used(half)).isEqualTo("4.0");

        mvc.perform(form(staff, "leave", "submit", leave("ANNUAL", "2030-12-28", "2030-12-29")))
                .andExpect(content().string(containsString("휴가 일수가 0일입니다")));
    }

    // ---------- 사진 ----------

    @Test
    void 사진이_아닌_파일과_열한_장째는_거절한다() throws Exception {
        MockMultipartFile fake = new MockMultipartFile("photos", "a.jpg", "image/jpeg", "사진 아님".getBytes());
        mvc.perform(form(staff, "trip", "save", List.of(fake), trip()))
                .andExpect(content().string(containsString("사진을 읽지 못했습니다")));
        mvc.perform(form(staff, "trip", "save", photos(11), trip()))
                .andExpect(content().string(containsString("10장까지")));
        assertThat(count(staff)).isZero();
    }

    // ---------- PDF ----------

    /** 만들어진 PDF와 그림은 build/pdf-check에 있다. 눈으로도 확인한다. */
    @Test
    void 문서_6종이_A4_PDF로_나온다() throws Exception {
        mvc.perform(post("/profile/signature").with(user(staff)).with(csrf()).param("signature", signature(Color.BLUE)));
        String[] payment = {"accountName", "통신비", "payee", "예시통신 <b>&\"'",
                "lines[0].accountName", "보통예금", "lines[0].description", "휴대폰 사용료 12월분", "lines[0].amount", "107,600"};
        String[] purchase = {"shop", "예시컴퓨터", "dueDate", "2027-01-30", "reason", "기존 모니터 고장으로 교체, 소모품 보충",
                "memo", "금액은 부가세 포함", "items[0].itemName", "모니터", "items[0].spec", "27인치", "items[0].quantity", "2",
                "items[0].unitPrice", "250,000", "items[1].itemName", "복사용지", "items[1].spec", "A4 80g 박스",
                "items[1].quantity", "3", "items[1].unitPrice", "25,000"};

        checkPdf("trip", 2, submitTripWithPhotos(staff, 3), "출장신청서", "출장을 신청하오니");
        checkPdf("leave", 1, submit(staff, "leave", leave("ANNUAL", "2029-01-08", "2029-01-09")), "휴가신청서", "총 연차");
        checkPdf("purchase", 1, submit(staff, "purchase", purchase), "구매신청서", "575,000");
        String[] deposit = {"accountName", "보통예금", "payer", "우리은행",
                "lines[0].accountName", "현금", "lines[0].description", "우리은행 인출 (식대)", "lines[0].amount", "500,000"};
        checkPdf("deposit", 2, submit(staff, "deposit", photos(3), deposit), "입금전표", "입금처", "우리은행 인출 (식대)", "500,000");
        checkPdf("payment", 2, submit(staff, "payment", photos(3), payment), "출금전표", "예시통신 <b>&\"'");
        checkPdf("transfer", 1, submit(staff, "transfer", photos(2), transfer("50,000", "50,000")), "대체전표", "차변");
    }

    private void checkPdf(String name, int pages, long id, String... texts) throws Exception {
        assertThat(textOf(pdf(id))).contains("미승인");
        mvc.perform(approve(id, ceo, "CEO"));
        byte[] pdf = pdf(id);
        Path folder = Files.createDirectories(Path.of("build/pdf-check"));
        Files.write(folder.resolve(name + ".pdf"), pdf);
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(document.getNumberOfPages()).isEqualTo(pages);
            assertThat(document.getPage(0).getMediaBox().getWidth()).isBetween(595f, 596f);
            assertThat(document.getPage(0).getMediaBox().getHeight()).isBetween(841f, 843f);
            for (int i = 0; i < pages; i++) {
                File image = folder.resolve(name + "-" + (i + 1) + ".png").toFile();
                ImageIO.write(new PDFRenderer(document).renderImageWithDPI(i, 80), "png", image);
            }
        }
        // 제목은 자간이 넓어 글자 사이에 공백이 들어간 채로 읽힌다
        assertThat(textOf(pdf)).containsIgnoringWhitespaces(docNo(id), "홍길동").containsIgnoringWhitespaces(texts)
                .doesNotContain("미승인");
    }

    private String textOf(byte[] pdf) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    // ---------- 화면 ----------

    @Test
    void 모든_화면이_열리고_미리보기는_저장하지_않는다() throws Exception {
        submitTrip(staff);
        for (String path : List.of("/documents", "/documents?type=trip&status=PENDING&q=부산&from=2020-01-01&to=",
                "/profile", "/documents/trip/new", "/documents/leave/new", "/documents/purchase/new",
                "/documents/deposit/new", "/documents/payment/new", "/documents/transfer/new")) {
            mvc.perform(get(path).with(user(staff))).andExpect(status().isOk());
        }
        mvc.perform(get("/documents?q=부산").with(user(staff))).andExpect(content().string(containsString("출장신청서 · 홍길동")));
        mvc.perform(get("/documents?q=없는말").with(user(staff))).andExpect(content().string(containsString("문서가 없습니다.")));
        for (String path : List.of("/approvals", "/approvals/done")) {
            mvc.perform(get(path).with(user(ceo).roles("CEO"))).andExpect(status().isOk());
            mvc.perform(get(path).with(user(staff))).andExpect(status().isForbidden());
        }
        mvc.perform(get("/admin").with(user(admin).roles("ADMIN"))).andExpect(status().isOk());
        mvc.perform(get("/admin").with(user(staff))).andExpect(status().isForbidden());

        long before = count(staff);
        mvc.perform(post("/documents/trip/preview").with(user(staff)).with(csrf())
                        .param("destination", "<script>x</script>").param("startDate", "이상한 날짜"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("&lt;script&gt;")));
        assertThat(count(staff)).isEqualTo(before);
    }

    @Test
    void 문서함_상태별_건수는_검색_조건과_열람_권한을_따른다() throws Exception {
        long pending = submitTrip(staff);
        long draft = save(staff, "trip", trip());
        long otherPending = submitTrip(other);
        long otherDraft = save(other, "trip", trip());
        String keyword = "정기점검 & " + pending;
        jdbc.update("UPDATE documents SET title = ? WHERE id IN (?, ?, ?, ?)",
                keyword, pending, draft, otherPending, otherDraft);

        mvc.perform(get("/documents").with(user(staff)).param("q", keyword)
                        .param("type", "trip").param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalCount", 2L))
                .andExpect(model().attribute("statusCounts", Map.of(DocumentStatus.PENDING, 1L, DocumentStatus.DRAFT, 1L)))
                .andExpect(content().string(containsString("href=\"/documents/" + pending + "\"")))
                .andExpect(content().string(not(containsString("href=\"/documents/" + draft + "\""))));

        mvc.perform(get("/documents").with(user(ceo).roles("CEO")).param("q", keyword).param("type", "trip"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalCount", 2L))
                .andExpect(model().attribute("statusCounts", Map.of(DocumentStatus.PENDING, 2L)));
    }

    @Test
    void 신청서_메뉴에는_본인이_쓴_그_종류의_문서만_나온다() throws Exception {
        String mine = "href=\"/documents/" + submitTrip(staff) + "\"";
        String draft = "href=\"/documents/" + save(staff, "trip", trip()) + "\"";
        String myLeave = "href=\"/documents/" + submit(staff, "leave", leave("ANNUAL", "2029-01-08", "2029-01-09")) + "\"";
        String others = "href=\"/documents/" + submitTrip(other) + "\"";

        mvc.perform(get("/documents/new").with(user(staff))).andExpect(redirectedUrl("/documents/leave"));
        for (String path : List.of("/documents/trip", "/documents/trip?type=leave")) {
            mvc.perform(get(path).with(user(staff))).andExpect(status().isOk())
                    .andExpect(content().string(containsString(mine)))
                    .andExpect(content().string(containsString(draft)))
                    .andExpect(content().string(not(containsString(myLeave))))
                    .andExpect(content().string(not(containsString(others))));
        }
        // 사장님은 문서함에서 남의 문서를 볼 수 있지만 여기서는 본인 것만 본다
        mvc.perform(get("/documents/trip").with(user(ceo).roles("CEO"))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString(mine))))
                .andExpect(content().string(containsString("신청한 문서가 없습니다.")));
    }

    @Test
    void 숨긴_신청서는_메뉴와_검색_목록에_없다() throws Exception {
        mvc.perform(get("/documents/leave").with(user(staff))).andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/documents/payment\"")))
                .andExpect(content().string(not(containsString("href=\"/documents/trip\""))))
                .andExpect(content().string(not(containsString("href=\"/documents/purchase\""))));
        mvc.perform(get("/documents").with(user(staff))).andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"leave\"")))
                .andExpect(content().string(not(containsString("value=\"trip\""))))
                .andExpect(content().string(not(containsString("value=\"purchase\""))));
    }

    @Test
    void 신청서와_전표는_공통_메뉴_하나에_모여_있다() throws Exception {
        mvc.perform(get("/documents").with(user(staff))).andExpect(status().isOk())
                .andExpect(result -> {
                    String page = result.getResponse().getContentAsString();
                    int start = page.indexOf("<span>공통</span>");
                    assertThat(start).isPositive();
                    assertThat(page.substring(start, page.indexOf("</details>", start)))
                            .contains("href=\"/documents/leave\"", "href=\"/documents/deposit\"", "href=\"/documents/payment\"", "href=\"/documents/transfer\"");
                    // 회계에는 관리자용 화면만 남으므로 직원에게는 빈 메뉴를 보여주지 않는다
                    assertThat(page).doesNotContain("<span>회계</span>");
                });
    }

    @Test
    void 신규_버튼을_누르면_그_종류의_신청서가_열린다() throws Exception {
        for (String type : List.of("trip", "leave", "purchase", "deposit", "payment", "transfer")) {
            String form = "/documents/" + type + "/new";
            mvc.perform(get("/documents/" + type).with(user(staff)))
                    .andExpect(content().string(containsString("href=\"" + form + "\">신규</a>")));
            mvc.perform(get(form).with(user(staff))).andExpect(status().isOk())
                    .andExpect(content().string(containsString("id=\"document-form\"")))
                    .andExpect(content().string(containsString("action=\"/documents/" + type + "\"")));
        }
    }

    @Test
    void 작성_화면과_결재_상세가_각각의_업무_메뉴를_선택한다() throws Exception {
        long id = submit(staff, "leave", leave("ANNUAL", "2029-01-08", "2029-01-09"));
        for (String path : List.of("/documents/leave", "/documents/leave/new", "/documents/" + id)) {
            mvc.perform(get(path).with(user(staff))).andExpect(status().isOk())
                    .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                            .containsPattern("href=\"/documents/leave\"\\s+aria-current=\"page\""));
        }
        mvc.perform(get("/documents/" + id).with(user(ceo).roles("CEO"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/approvals\" aria-current=\"page\"")));
    }

    @Test
    void 문서함_메뉴는_사장님과_직원에게_권한별_문서함을_보여준다() throws Exception {
        for (String path : List.of("/approvals", "/approvals/done", "/documents")) {
            mvc.perform(get(path).with(user(ceo).roles("CEO"))).andExpect(status().isOk())
                    .andExpect(content().string(containsString("<span>문서함</span>")))
                    .andExpect(content().string(containsString("href=\"" + path + "\" aria-current=\"page\"")));
        }
        mvc.perform(get("/profile").with(user(ceo).roles("CEO"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/documents/mine\"")))
                .andExpect(content().string(containsString("href=\"/approvals/done\"")));
        mvc.perform(get("/documents").with(user(staff))).andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/documents\" aria-current=\"page\"")))
                .andExpect(content().string(not(containsString("href=\"/approvals/done\""))));
    }

    @Test
    void 관리자가_만든_계정은_비밀번호를_바꿔야_쓸_수_있다() throws Exception {
        String id = newEmployeeNo();
        mvc.perform(post("/admin/users").with(user(admin).roles("ADMIN")).with(csrf()).param("loginId", id)
                .param("password", "temp-pass-1").param("name", "새직원").param("roles", "STAFF").param("grantedDays", "11.5"));
        mvc.perform(get("/documents").with(user(id))).andExpect(status().is3xxRedirection());
        mvc.perform(post("/profile/password").with(user(id)).with(csrf()).param("current", "temp-pass-1")
                .param("next", "my-new-pass").param("nextAgain", "my-new-pass"));
        mvc.perform(get("/documents").with(user(id))).andExpect(status().isOk());
    }

    @Test
    void 사번이_숫자_8자리가_아니면_계정을_만들지_않는다() throws Exception {
        for (String no : List.of("", "1", "1234567", "123456789", "abcd1234", "1234 567", "１２３４５６７８")) {
            mvc.perform(post("/admin/users").with(user(admin).roles("ADMIN")).with(csrf()).param("loginId", no)
                    .param("password", "temp-pass-1").param("name", "새직원").param("roles", "STAFF"));
            assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE login_id = ?", Long.class, no)).isZero();
        }
    }
}
