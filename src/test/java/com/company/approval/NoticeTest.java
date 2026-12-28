package com.company.approval;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class NoticeTest extends FlowTestSupport {

    @Test
    void 관리자와_사장님이_쓴_공지는_모든_직원의_대시보드에_나온다() throws Exception {
        for (String writer : new String[] {admin, ceo}) {
            String title = "공지 " + writer;
            write(writer, "/notices", title, "첫 줄\n<b>둘째 줄</b>").andExpect(redirectedUrl("/"));
            long id = idOf(title);
            mvc.perform(get("/").with(user(staff))).andExpect(status().isOk())
                    .andExpect(content().string(containsString("href=\"/notices/" + id + "\"")))
                    .andExpect(content().string(containsString(title)))
                    .andExpect(content().string(not(containsString("href=\"/notices/new\""))));
            mvc.perform(get("/notices").with(user(staff))).andExpect(status().isOk())
                    .andExpect(content().string(containsString(title)));
            // 내용에 쓴 태그는 실행되지 않고 글자로 보인다
            mvc.perform(get("/notices/" + id).with(user(staff))).andExpect(status().isOk())
                    .andExpect(content().string(containsString("첫 줄\n&lt;b&gt;둘째 줄&lt;/b&gt;")))
                    .andExpect(content().string(not(containsString("/notices/" + id + "/edit"))));
            mvc.perform(get("/").with(user(writer)))
                    .andExpect(content().string(containsString("href=\"/notices/new\"")));
        }
    }

    @Test
    void 직원은_공지를_쓰거나_고치거나_지울_수_없다() throws Exception {
        String title = "권한 " + admin;
        write(admin, "/notices", title, "내용");
        long id = idOf(title);
        mvc.perform(get("/notices/new").with(user(staff))).andExpect(status().isForbidden());
        mvc.perform(get("/notices/" + id + "/edit").with(user(staff))).andExpect(status().isForbidden());
        write(staff, "/notices", "몰래", "내용").andExpect(status().isForbidden());
        write(staff, "/notices/" + id, "몰래", "내용").andExpect(status().isForbidden());
        write(staff, "/notices/" + id + "/delete", "", "").andExpect(status().isForbidden());
        assertEquals(id, idOf(title));
    }

    @Test
    void 공지를_고치고_지운다() throws Exception {
        String title = "수정 전 " + admin;
        write(admin, "/notices", title, "내용");
        long id = idOf(title);
        mvc.perform(get("/notices/" + id + "/edit").with(user(admin))).andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"" + title + "\"")));
        write(admin, "/notices/" + id, "수정 후 " + admin, "바뀐 내용").andExpect(redirectedUrl("/notices/" + id));
        assertEquals(id, idOf("수정 후 " + admin));

        write(admin, "/notices/" + id + "/delete", "", "").andExpect(redirectedUrl("/notices"));
        mvc.perform(get("/notices/" + id).with(user(staff))).andExpect(redirectedUrl("/notices"));
        write(admin, "/notices/" + id, "다시", "내용").andExpect(redirectedUrl("/notices"));
    }

    @Test
    void 제목이나_내용이_비면_쓰던_내용을_두고_이유를_보여준다() throws Exception {
        write(admin, "/notices", " ", "쓰던 내용").andExpect(status().isOk())
                .andExpect(content().string(containsString("제목을 입력해주세요.")))
                .andExpect(content().string(containsString("쓰던 내용")));
        write(admin, "/notices", "제목", "").andExpect(status().isOk())
                .andExpect(content().string(containsString("내용을 입력해주세요.")));
    }

    private ResultActions write(String who, String url, String title, String content) throws Exception {
        return mvc.perform(post(url).with(user(who)).with(csrf()).param("title", title).param("content", content));
    }

    private long idOf(String title) {
        return jdbc.queryForObject("SELECT id FROM notices WHERE title = ?", Long.class, title);
    }
}
