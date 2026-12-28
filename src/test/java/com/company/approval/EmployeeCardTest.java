package com.company.approval;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;

/** 내 정보 화면의 인사카드. */
class EmployeeCardTest extends FlowTestSupport {

    private static final String[] CARD = {"hireDate", "2020-03-02", "department", "영업부", "employmentType", "정규직",
            "gender", "여", "birthDate", "1990-05-06", "phone", "010-1234-5678", "email", "a@example.com",
            "educations[0].title", "예시대학교", "educations[0].startMonth", "2009-03", "educations[0].endMonth", "2013-02",
            "careers[0].title", "",                       // 비워 둔 줄은 저장하지 않는다
            "careers[1].title", "예시상사", "licenses[0].title", "정보처리기사"};

    @Test
    void 저장한_인사카드가_다시_보인다() throws Exception {
        show(staff).andExpect(status().isOk()).andExpect(content().string(containsString("인사카드")));

        mvc.perform(card(staff, photo(), CARD)).andExpect(redirectedUrl("/profile"));

        show(staff).andExpect(content().string(containsString("value=\"2020-03-02\"")))
                .andExpect(content().string(containsString("value=\"정규직\" selected")))
                .andExpect(content().string(containsString("value=\"여\" selected")))
                .andExpect(content().string(containsString("value=\"예시대학교\"")))
                .andExpect(content().string(containsString("value=\"2013-02\"")))
                .andExpect(content().string(containsString("value=\"정보처리기사\"")))
                .andExpect(content().string(containsString("name=\"careers[0].title\" value=\"예시상사\"")))
                .andExpect(content().string(containsString("근속 ")));
        show(other).andExpect(content().string(not(containsString("예시대학교"))));
    }

    @Test
    void 사진은_본인만_보고_다시_고르지_않으면_그대로다() throws Exception {
        mvc.perform(get("/profile/photo").with(user(staff))).andExpect(status().isNotFound());
        mvc.perform(card(staff, photo(), CARD)).andExpect(redirectedUrl("/profile"));
        mvc.perform(card(staff, null, "department", "총무부")).andExpect(redirectedUrl("/profile"));

        mvc.perform(get("/profile/photo").with(user(staff))).andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"));
        mvc.perform(get("/profile/photo").with(user(other))).andExpect(status().isNotFound());
        assertEquals(0, histories(staff));
    }

    @Test
    void 잘못_쓰면_저장하지_않고_쓰던_내용을_보여준다() throws Exception {
        mvc.perform(card(staff, null, "department", "영업부", "phone", "전화 없음",
                        "careers[0].startMonth", "2020-05", "careers[0].endMonth", "2020-01"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"영업부\"")))
                .andExpect(content().string(containsString("휴대전화는 숫자와 -로")))
                .andExpect(content().string(containsString("이름을 입력해주세요")))
                .andExpect(content().string(containsString("시작한 달보다 빠를 수 없습니다")));

        MockMultipartFile text = new MockMultipartFile("photo", "a.jpg", "image/jpeg", "사진 아님".getBytes());
        mvc.perform(card(staff, text, CARD)).andExpect(status().isOk())
                .andExpect(content().string(containsString("사진을 읽지 못했습니다")));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM employee_cards c JOIN users u ON u.id = c.user_id"
                + " WHERE u.login_id = ?", Integer.class, staff));
    }

    @Test
    void 비밀번호를_바꾸기_전에는_인사카드가_보이지_않고_비밀번호의_빈칸은_지우지_않는다() throws Exception {
        jdbc.update("UPDATE users SET must_change_password = TRUE WHERE login_id = ?", staff);
        show(staff).andExpect(status().isOk()).andExpect(content().string(not(containsString("card-form"))));

        mvc.perform(post("/profile/password").with(user(staff)).with(csrf()).param("current", "test-pass-1")
                .param("next", " new-pass-1 ").param("nextAgain", " new-pass-1 ")).andExpect(redirectedUrl("/profile"));
        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE login_id = ?", String.class, staff);
        assertTrue(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().matches(" new-pass-1 ", hash));
    }

    @Test
    void 관리자만_직원의_인사카드와_사진을_본다() throws Exception {
        Long id = jdbc.queryForObject("SELECT id FROM users WHERE login_id = ?", Long.class, staff);
        String path = "/admin/users/" + id;
        // 아직 쓰지 않은 카드도 열린다
        mvc.perform(get(path + "/card").with(user(admin).roles("ADMIN"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("사진 없음")));
        mvc.perform(get(path + "/photo").with(user(admin).roles("ADMIN"))).andExpect(status().isNotFound());

        mvc.perform(card(staff, photo(), CARD)).andExpect(redirectedUrl("/profile"));

        mvc.perform(get(path + "/card").with(user(admin).roles("ADMIN"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("홍길동 인사카드")))
                .andExpect(content().string(containsString("2020.03.02 (근속 ")))
                .andExpect(content().string(containsString("예시대학교")))
                .andExpect(content().string(containsString("2009-03 ~ 2013-02")))
                .andExpect(content().string(containsString("정보처리기사")));
        mvc.perform(get(path + "/photo").with(user(admin).roles("ADMIN"))).andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"));

        for (String page : new String[] {"/card", "/photo"}) {
            mvc.perform(get(path + page).with(user(other).roles("STAFF"))).andExpect(status().isForbidden());
            mvc.perform(get(path + page).with(user(ceo).roles("CEO"))).andExpect(status().isForbidden());
        }
        mvc.perform(get("/admin").with(user(admin).roles("ADMIN")))
                .andExpect(content().string(containsString(path + "/card")));
        mvc.perform(get("/admin/users/999999999/card").with(user(admin).roles("ADMIN")))
                .andExpect(redirectedUrl("/admin"));
    }

    @Test
    void 비밀번호를_틀리면_비밀번호_창을_다시_열어_이유를_보여준다() throws Exception {
        show(staff).andExpect(content().string(containsString("id=\"password-dialog\"")))
                .andExpect(content().string(not(containsString("data-open-now"))));
        mvc.perform(post("/profile/password").with(user(staff)).with(csrf()).param("current", "wrong-pass")
                        .param("next", "new-pass-1").param("nextAgain", "new-pass-1"))
                .andExpect(redirectedUrl("/profile"))
                .andExpect(flash().attribute("passwordError", containsString("지금 비밀번호가 맞지 않습니다")));
        mvc.perform(get("/profile").with(user(staff)).flashAttr("passwordError", "지금 비밀번호가 맞지 않습니다."))
                .andExpect(content().string(containsString("data-open-now")))
                .andExpect(content().string(containsString("지금 비밀번호가 맞지 않습니다.")));
    }

    private ResultActions show(String who) throws Exception {
        return mvc.perform(get("/profile").with(user(who)));
    }

    private RequestBuilder card(String who, MockMultipartFile photo, String... values) {
        var request = multipart("/profile/card");
        if (photo != null) {
            request.file(photo);
        }
        for (int i = 0; i < values.length; i += 2) {
            request.param(values[i], values[i + 1]);
        }
        request.with(user(who)).with(csrf());
        return request;
    }

    private MockMultipartFile photo() {
        return new MockMultipartFile("photo", "증명사진.png", "image/png", image(300, 400, Color.GRAY));
    }

    private int histories(String who) {
        return jdbc.queryForObject("SELECT count(*) FROM employee_histories h JOIN users u ON u.id = h.user_id"
                + " WHERE u.login_id = ?", Integer.class, who);
    }
}
