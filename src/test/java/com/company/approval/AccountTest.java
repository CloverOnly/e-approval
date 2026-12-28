package com.company.approval;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** "회계" 메뉴의 계정과목, 상대과목 관리. */
class AccountTest extends FlowTestSupport {

    private static final String URL = "/admin/counter-accounts";

    @Test
    void 추가하고_고치고_지우면_출금전표의_추천_목록이_바뀐다() throws Exception {
        String name = "예금" + newEmployeeNo();
        send("", " " + name + " ").andExpect(redirectedUrl(URL));
        mvc.perform(get(URL).with(user(admin).roles("ADMIN"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"" + name + "\"")));
        paymentForm().andExpect(content().string(containsString(option(name))));

        String renamed = name + "-수정";
        send("/" + idOf(name), renamed).andExpect(redirectedUrl(URL));
        paymentForm().andExpect(content().string(containsString(option(renamed))))
                .andExpect(content().string(not(containsString(option(name)))));

        send("/" + idOf(renamed) + "/delete", "").andExpect(redirectedUrl(URL));
        paymentForm().andExpect(content().string(not(containsString(option(renamed)))));
    }

    @Test
    void 계정과목은_전표_세_종류에_나오고_상대과목과_섞이지_않는다() throws Exception {
        String name = "비용" + newEmployeeNo();
        String url = "/admin/accounts";
        post(url, name).andExpect(redirectedUrl(url));
        post(url, name).andExpect(redirectedUrl(url))
                .andExpect(flash().attribute("error", containsString("이미 목록에 있습니다")));
        assertEquals(List.of("ACCOUNT"), kinds(name));
        for (String type : List.of("deposit", "payment", "transfer")) {
            mvc.perform(get("/documents/" + type + "/new").with(user(staff))).andExpect(status().isOk())
                    .andExpect(content().string(matchesPattern(datalist("accounts", name))))
                    .andExpect(content().string(not(matchesPattern(datalist("counter-accounts", name)))));
        }

        // 다른 종류의 주소로는 고치거나 지울 수 없고, 같은 이름을 양쪽에 둘 수는 있다
        Long id = idOf(name);
        refused("/" + id, name + "-2", "이미 지워진");
        send("/" + id + "/delete", "");
        assertEquals(List.of("ACCOUNT"), kinds(name));
        send("", name);
        assertEquals(List.of("ACCOUNT", "COUNTER"), kinds(name));

        post(url + "/" + id, name + "-수정").andExpect(redirectedUrl(url));
        post(url + "/" + id + "/delete", "").andExpect(redirectedUrl(url));
        assertEquals(List.of("COUNTER"), kinds(name));
        assertEquals(0, saved(name + "-수정"));
    }

    @Test
    void 빈_이름과_긴_이름과_같은_이름은_막고_이유를_보여준다() throws Exception {
        String name = "예금" + newEmployeeNo();
        String second = name + "-2";
        send("", name);
        send("", second);

        refused("", "   ", "50자 안으로");
        refused("", "가".repeat(51), "50자 안으로");
        refused("", name, "이미 목록에 있습니다");
        refused("/" + idOf(second), name, "이미 목록에 있습니다");
        refused("/999999999", name + "-3", "이미 지워진");
        assertEquals(1, saved(name));
        assertEquals(1, saved(second));
    }

    @Test
    void 관리_권한이_없으면_메뉴가_없고_주소로도_들어갈_수_없다() throws Exception {
        String name = "예금" + newEmployeeNo();
        mvc.perform(get("/documents").with(user(staff))).andExpect(content().string(not(containsString("/admin/accounts"))));
        mvc.perform(get("/documents").with(user(admin))).andExpect(content().string(containsString("/admin/accounts")));

        mvc.perform(get(URL).with(user(staff).roles("STAFF"))).andExpect(status().isForbidden());
        mvc.perform(MockMvcRequestBuilders.post(URL).with(user(ceo).roles("CEO")).with(csrf()).param("name", name))
                .andExpect(status().isForbidden());
        assertEquals(0, saved(name));
    }

    private ResultActions send(String path, String name) throws Exception {
        return post(URL + path, name);
    }

    private ResultActions post(String url, String name) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post(url).with(user(admin).roles("ADMIN")).with(csrf()).param("name", name));
    }

    private void refused(String path, String name, String reason) throws Exception {
        send(path, name).andExpect(redirectedUrl(URL)).andExpect(flash().attribute("error", containsString(reason)));
    }

    private ResultActions paymentForm() throws Exception {
        return mvc.perform(get("/documents/payment/new").with(user(staff))).andExpect(status().isOk())
                .andExpect(content().string(containsString("list=\"counter-accounts\"")));
    }

    private String option(String name) {
        return "<option value=\"" + name + "\">";
    }

    /** 그 datalist 안에 이름이 있는 화면. */
    private String datalist(String listId, String name) {
        return "(?s).*<datalist id=\"" + listId + "\">(?:(?!</datalist>).)*" + option(name) + ".*";
    }

    private List<String> kinds(String name) {
        return jdbc.queryForList("SELECT kind FROM accounts WHERE name = ? ORDER BY kind", String.class, name);
    }

    private Long idOf(String name) {
        return jdbc.queryForObject("SELECT id FROM accounts WHERE name = ?", Long.class, name);
    }

    private int saved(String name) {
        return jdbc.queryForObject("SELECT count(*) FROM accounts WHERE name = ?", Integer.class, name);
    }
}
