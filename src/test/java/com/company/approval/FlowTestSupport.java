package com.company.approval;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.company.approval.user.UserForm;
import com.company.approval.user.UserService;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 화면 요청부터 DB, PDF까지 이어서 확인한다. PostgreSQL이 있어야 하므로 TEST_DB_URL이 없으면 건너뛴다.
 * 접수 권한 말고는 자료를 지우지 않고 테스트마다 새 사용자를 만든다.
 */
@org.springframework.test.context.ActiveProfiles("postgresql")
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
abstract class FlowTestSupport {

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestDatabase::url);
        registry.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
        registry.add("app.storage-dir", () -> "build/test-files");
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserService userService;

    String staff;
    String other;
    String ceo;
    String admin;

    @BeforeEach
    void createUsers() {
        // 접수자가 있으면 모든 문서가 접수부터 거친다. 접수를 보는 테스트만 따로 권한을 준다
        jdbc.update("DELETE FROM user_roles WHERE role = 'RECEIVER'");
        staff = newUser("홍길동", "대리", "STAFF");
        other = newUser("이예시", "사원", "STAFF");
        ceo = newUser("김대표", "대표", "CEO");
        admin = newUser("박관리", null, "ADMIN");
    }

    // ---------- 도우미 ----------

    protected String newUser(String name, String position, String role) {
        UserForm form = new UserForm();
        form.setLoginId(newEmployeeNo());
        form.setPassword("test-pass-1");
        form.setName(name);
        form.setPositionName(position);
        form.setRoles(List.of(role));
        userService.create(form);
        jdbc.update("UPDATE users SET must_change_password = FALSE WHERE login_id = ?", form.getLoginId());
        return form.getLoginId();
    }

    /** 자료를 지우지 않으므로 이미 쓴 사번은 피한다. */
    protected String newEmployeeNo() {
        String no;
        do {
            no = String.format("%08d", ThreadLocalRandom.current().nextInt(100_000_000));
        } while (jdbc.queryForObject("SELECT count(*) FROM users WHERE login_id = ?", Long.class, no) > 0);
        return no;
    }

    protected String[] trip() {
        return new String[] {"startDate", "2027-01-11", "endDate", "2027-01-12", "destination", "부산광역시",
                "visitPlace", "예시상사", "transport", "KTX", "purpose", "신규 장비 설치 및 사용 교육",
                "plan", "1일차: 이동, 현장 확인\n2일차: 시운전, 담당자 교육, 복귀",
                "expenses[0].itemName", "교통비", "expenses[0].amount", "120,000", "expenses[0].note", "KTX 왕복",
                "expenses[1].itemName", "숙박비", "expenses[1].amount", "80000", "expenses[1].note", "1박"};
    }

    protected String[] transfer(String debit, String credit) {
        return new String[] {"rows[0].debit.accountName", "보통예금", "rows[0].debit.amount", debit,
                "rows[0].credit.accountName", "미수금", "rows[0].credit.amount", credit};
    }

    protected String[] leave(String kind, String start, String end) {
        return new String[] {"kind", kind, "startDate", start, "endDate", end, "reason", "개인 사유"};
    }

    protected String[] with(String[] values, String... more) {
        String[] all = Arrays.copyOf(values, values.length + more.length);
        System.arraycopy(more, 0, all, values.length, more.length);
        return all;
    }

    protected RequestBuilder form(String who, String type, String action, String... values) {
        return form(who, type, action, List.of(), values);
    }

    protected RequestBuilder form(String who, String type, String action,
                                               List<MockMultipartFile> photos, String... values) {
        var request = multipart("/documents/" + type);
        photos.forEach(request::file);
        request.param("action", action).param("writtenOn", "2027-01-04");
        for (int i = 0; i < values.length; i += 2) {
            request.param(values[i], values[i + 1]);
        }
        request.with(user(who)).with(csrf());
        return request;
    }

    protected long save(String who, String type, String... values) throws Exception {
        String url = mvc.perform(form(who, type, "save", values)).andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();
        return Long.parseLong(url.replaceAll("\\D", ""));
    }

    protected long submit(String who, String type, String... values) throws Exception {
        return submit(who, type, List.of(), values);
    }

    protected long submit(String who, String type, List<MockMultipartFile> photos, String... values) throws Exception {
        String url = mvc.perform(form(who, type, "submit", photos, values)).andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();
        return Long.parseLong(url.replaceAll("\\D", ""));
    }

    protected long submitTrip(String who) throws Exception {
        return submit(who, "trip", trip());
    }

    protected long submitTripWithPhotos(String who, int count) throws Exception {
        return submit(who, "trip", photos(count), trip());
    }

    protected MockHttpServletRequestBuilder approve(long id, String who, String... roles) {
        return approve(id, version(id), who, roles);
    }

    protected MockHttpServletRequestBuilder approve(long id, int version, String who, String... roles) {
        return post("/approvals/" + id + "/approve").with(user(who).roles(roles)).with(csrf())
                .param("version", "" + version).param("signature", signature(Color.BLACK));
    }

    protected MockHttpServletRequestBuilder reject(long id, String reason) {
        return post("/approvals/" + id + "/reject").with(user(ceo).roles("CEO")).with(csrf())
                .param("version", "" + version(id)).param("reason", reason);
    }

    protected byte[] pdf(long id) throws Exception {
        return mvc.perform(get("/documents/" + id + "/pdf").with(user(staff))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
    }

    protected String statusOf(long id) {
        return jdbc.queryForObject("SELECT status FROM documents WHERE id = ?", String.class, id);
    }

    protected String docNo(long id) {
        return jdbc.queryForObject("SELECT doc_no FROM documents WHERE id = ?", String.class, id);
    }

    protected int version(long id) {
        return jdbc.queryForObject("SELECT version FROM documents WHERE id = ?", Integer.class, id);
    }

    protected long count(String loginId) {
        return jdbc.queryForObject("SELECT count(*) FROM documents d JOIN users u ON u.id = d.writer_id WHERE u.login_id = ?",
                Long.class, loginId);
    }

    protected String days(long id) {
        return jdbc.queryForObject("SELECT days::text FROM leave_details WHERE document_id = ?", String.class, id);
    }

    protected String used(long id) {
        return jdbc.queryForObject("SELECT used_days::text FROM leave_details WHERE document_id = ?", String.class, id);
    }

    protected List<MockMultipartFile> photos(int count) {
        List<MockMultipartFile> photos = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            boolean wide = i % 2 == 0;
            photos.add(new MockMultipartFile("photos", "영수증" + i + ".png", "image/png",
                    image(wide ? 900 : 500, wide ? 500 : 900, new Color(200, 220 - i * 10, 240))));
        }
        return photos;
    }

    protected String signature(Color color) {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(image(300, 120, color));
    }

    protected byte[] image(int width, int height, Color color) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(color);
        g.fillOval(0, 0, width, height);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return out.toByteArray();
    }
}
