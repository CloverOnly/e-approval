package com.company.approval.accounting;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** "회계" 메뉴의 계정과목, 상대과목 관리 화면. /admin 아래에 있어 ADMIN만 들어올 수 있다. */
@Controller
@RequestMapping("/admin/{kind:accounts|counter-accounts}")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public String list(@PathVariable AccountKind kind, Model model) {
        model.addAttribute("kind", kind);
        model.addAttribute("accounts", accountService.findAll(kind));
        return "accounting/accounts";
    }

    @PostMapping
    public String add(@PathVariable AccountKind kind, @RequestParam String name, RedirectAttributes redirect) {
        accountService.add(kind, name);
        return backToList(kind, "을 추가했습니다.", redirect);
    }

    @PostMapping("/{id:\\d+}")
    public String rename(@PathVariable AccountKind kind, @PathVariable Long id, @RequestParam String name,
                         RedirectAttributes redirect) {
        accountService.rename(kind, id, name);
        return backToList(kind, " 이름을 고쳤습니다.", redirect);
    }

    @PostMapping("/{id:\\d+}/delete")
    public String delete(@PathVariable AccountKind kind, @PathVariable Long id, RedirectAttributes redirect) {
        accountService.delete(kind, id);
        return backToList(kind, "을 지웠습니다.", redirect);
    }

    private String backToList(AccountKind kind, String result, RedirectAttributes redirect) {
        redirect.addFlashAttribute("message", kind.getLabel() + result);
        return "redirect:/admin/" + kind.getPath();
    }
}
