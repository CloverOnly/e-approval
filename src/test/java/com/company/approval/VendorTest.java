package com.company.approval;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** "회계" 메뉴의 거래처 관리. */
class VendorTest extends FlowTestSupport {

    private static final String URL = "/admin/vendors";

    @Test
    void 등록한_내용을_모두_다시_불러온다() throws Exception {
        String no = newBusinessNo();
        String name = "예시상사" + no;
        String[] values = {"name", name, "businessNo", no, "ceoName", "김대표", "businessType", "도소매",
                "businessItem", "사무용품", "address", "서울시 예시구 1", "phone", "02-123-4567", "fax", "02-123-4568",
                "managerName", "이담당", "managerPhone", "010-1111-2222", "email", "a@example.com",
                "bankName", "예시은행", "accountNo", "110-222-333333", "accountHolder", "예시상사 주식회사"};
        post("", with(values, "memo", "매월 말일 결제")).andExpect(redirectedUrl(URL));

        ResultActions page = open("/" + idOf(name)).andExpect(status().isOk())
                .andExpect(content().string(containsString("매월 말일 결제</textarea>")));
        for (int i = 0; i < values.length; i += 2) {
            String expected = values[i].equals("businessNo") ? dashed(no) : values[i + 1];
            page.andExpect(content().string(containsString("name=\"" + values[i] + "\" value=\"" + expected + "\"")));
        }
    }

    @Test
    void 문서에는_이름만_나오고_고치고_지우면_따라_바뀐다() throws Exception {
        String no = newBusinessNo();
        String name = "예시상사" + no;
        post("", "name", " " + name + " ", "bankName", "예시은행", "accountNo", no).andExpect(redirectedUrl(URL));
        for (String type : new String[] {"deposit", "purchase"}) {
            documentForm(type).andExpect(content().string(containsString("list=\"vendors\"")))
                    .andExpect(content().string(containsString(option(name))))
                    .andExpect(content().string(not(containsString("예시은행"))));
        }

        String path = "/" + idOf(name);
        post(path, "name", name + "-수정").andExpect(redirectedUrl(URL));
        documentForm("deposit").andExpect(content().string(containsString(option(name + "-수정"))))
                .andExpect(content().string(not(containsString(option(name)))));

        post(path + "/delete").andExpect(redirectedUrl(URL));
        documentForm("deposit").andExpect(content().string(not(containsString(option(name + "-수정")))));
        open(path).andExpect(redirectedUrl(URL)).andExpect(flash().attribute("error", containsString("이미 지워진")));
        refused(path, "이미 지워진", "name", name);
    }

    @Test
    void 이름과_사업자등록번호로_찾는다() throws Exception {
        String no = newBusinessNo();
        String name = "Example" + no;
        post("", "name", name, "businessNo", dashed(no)).andExpect(redirectedUrl(URL));
        for (String q : new String[] {"", "example" + no, no, dashed(no)}) {
            search(q).andExpect(status().isOk()).andExpect(content().string(containsString(name)));
        }
        search("없는거래처" + no).andExpect(content().string(containsString("찾는 거래처가 없습니다")));
    }

    @Test
    void 잘못_쓰면_저장하지_않고_쓰던_내용과_이유를_보여준다() throws Exception {
        String no = newBusinessNo();
        String name = "예시상사" + no;
        refused("", "이름을 입력해주세요", "name", "  ");
        refused("", "숫자 10자리로", "name", name, "businessNo", "123");
        refused("", "이메일 주소를 다시", "name", name, "email", "주소아님");
        refused("", "은행과 계좌번호는 함께", "name", name, "bankName", "예시은행")
                .andExpect(content().string(containsString("value=\"예시은행\"")));
        assertEquals(0, saved(name));

        post("", "name", name, "businessNo", no).andExpect(redirectedUrl(URL));
        refused("", "같은 이름의 거래처가", "name", name);
        refused("", "같은 사업자등록번호의 거래처가", "name", name + "-2", "businessNo", dashed(no));
        assertEquals(1, saved(name));
        assertEquals(0, saved(name + "-2"));
    }

    @Test
    void 관리_권한이_없으면_들어갈_수_없다() throws Exception {
        String name = "예시상사" + newBusinessNo();
        for (String path : new String[] {"", "/new", "/1"}) {
            mvc.perform(get(URL + path).with(user(staff))).andExpect(status().isForbidden());
        }
        mvc.perform(MockMvcRequestBuilders.post(URL).with(user(ceo).roles("CEO")).with(csrf()).param("name", name))
                .andExpect(status().isForbidden());
        assertEquals(0, saved(name));
        open("/new").andExpect(status().isOk()).andExpect(content().string(containsString("거래처 등록")));
    }

    private ResultActions open(String path) throws Exception {
        return mvc.perform(get(URL + path).with(user(admin).roles("ADMIN")));
    }

    private ResultActions search(String q) throws Exception {
        return mvc.perform(get(URL).param("q", q).with(user(admin).roles("ADMIN")));
    }

    private ResultActions post(String path, String... values) throws Exception {
        var request = MockMvcRequestBuilders.post(URL + path);
        for (int i = 0; i < values.length; i += 2) {
            request.param(values[i], values[i + 1]);
        }
        return mvc.perform(request.with(user(admin).roles("ADMIN")).with(csrf()));
    }

    private ResultActions refused(String path, String reason, String... values) throws Exception {
        return post(path, values).andExpect(status().isOk()).andExpect(content().string(containsString(reason)));
    }

    private ResultActions documentForm(String type) throws Exception {
        return mvc.perform(get("/documents/" + type + "/new").with(user(staff))).andExpect(status().isOk());
    }

    private String option(String name) {
        return "<option value=\"" + name + "\">";
    }

    /** 겹치지 않는 사번 8자리 앞에 두 자리를 붙인다. */
    private String newBusinessNo() {
        return "10" + newEmployeeNo();
    }

    private String dashed(String no) {
        return no.substring(0, 3) + "-" + no.substring(3, 5) + "-" + no.substring(5);
    }

    private Long idOf(String name) {
        return jdbc.queryForObject("SELECT id FROM vendors WHERE name = ?", Long.class, name);
    }

    private int saved(String name) {
        return jdbc.queryForObject("SELECT count(*) FROM vendors WHERE name = ?", Integer.class, name);
    }
}
