package com.company.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.company.approval.menu.MenuItem;
import java.util.Arrays;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** 메뉴 관리. 메뉴 설정은 모두에게 적용되므로 테스트가 끝나면 처음 값으로 돌려놓는다. */
class MenuTest extends FlowTestSupport {

    @AfterEach
    void restore() {
        jdbc.update("DELETE FROM hidden_menus");
        jdbc.update("INSERT INTO hidden_menus (menu_key) VALUES ('TRIP'), ('PURCHASE')");
    }

    @Test
    void 모든_메뉴를_하나하나_숨기고_다시_표시할_수_있다() throws Exception {
        for (String role : new String[] {"CEO", "ACCOUNTANT", "RECEIVER"}) {
            jdbc.update("INSERT INTO user_roles (user_id, role) SELECT id, ? FROM users WHERE login_id = ?", role, admin);
        }
        save(MenuItem.values());
        String all = sidebar(admin);
        for (MenuItem item : MenuItem.values()) {
            assertThat(all).containsPattern(link(item));
        }
        for (MenuItem hidden : MenuItem.values()) {
            save(Arrays.stream(MenuItem.values()).filter(item -> item != hidden).toArray(MenuItem[]::new));
            String menus = sidebar(admin);
            for (MenuItem item : MenuItem.values()) {
                assertThat(Pattern.compile(link(item)).matcher(menus).find())
                        .as("%s을 숨겼을 때 %s", hidden, item).isEqualTo(item != hidden);
            }
        }
    }

    @Test
    void 모두_숨겨도_메뉴_관리는_남고_화면은_주소로_열린다() throws Exception {
        save();
        assertThat(sidebar(admin)).contains("href=\"/admin/menus\"").doesNotContain("href=\"/notices\"");
        assertThat(sidebar(staff)).doesNotContain("<a ");
        mvc.perform(get("/documents/new").with(user(staff))).andExpect(redirectedUrl("/documents"));
        for (String path : new String[] {"/documents", "/documents/leave", "/notices"}) {
            mvc.perform(get(path).with(user(staff))).andExpect(status().isOk());
        }
    }

    @Test
    void 표시한_신청서는_검색_목록에도_나온다() throws Exception {
        save(MenuItem.TRIP);
        String page = mvc.perform(get("/documents").with(user(staff))).andReturn().getResponse().getContentAsString();
        assertThat(page).contains("value=\"trip\"").doesNotContain("value=\"leave\"");
    }

    @Test
    void 지금_설정이_체크로_보인다() throws Exception {
        save(MenuItem.NOTICE);
        String page = mvc.perform(get("/admin/menus").with(user(admin))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(page).containsPattern("value=\"NOTICE\"\\s+checked").doesNotContainPattern("value=\"HOME\"\\s+checked");
    }

    @Test
    void 관리자가_아니면_메뉴를_바꿀_수_없다() throws Exception {
        for (String who : new String[] {staff, ceo}) {
            mvc.perform(get("/admin/menus").with(user(who))).andExpect(status().isForbidden());
            mvc.perform(post("/admin/menus").with(user(who)).with(csrf())).andExpect(status().isForbidden());
            assertThat(sidebar(who)).contains("href=\"/notices\"").doesNotContain("/admin/menus");
        }
    }

    private void save(MenuItem... shown) throws Exception {
        var request = post("/admin/menus").with(user(admin)).with(csrf());
        for (MenuItem item : shown) {
            request.param("shown", item.name());
        }
        mvc.perform(request).andExpect(redirectedUrl("/admin/menus"));
    }

    private String sidebar(String who) throws Exception {
        String page = mvc.perform(get("/profile").with(user(who))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int start = page.indexOf("<nav aria-label=\"업무 메뉴\">");
        return page.substring(start, page.indexOf("</nav>", start));
    }

    private String link(MenuItem item) {
        return ">\\s*" + Pattern.quote(item.getLabel()) + "\\s*<";
    }
}
