package com.company.approval.corpcard;

import com.company.approval.accounting.AccountKind;
import com.company.approval.accounting.AccountService;
import java.security.Principal;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/accounting/settings")
public class AccountingSettingController {

    private final AccountingSettingService settingService;
    private final AccountService accountService;

    public AccountingSettingController(AccountingSettingService settingService, AccountService accountService) {
        this.settingService = settingService;
        this.accountService = accountService;
    }

    @GetMapping
    public String form(Model model) {
        model.addAttribute("keys", AccountingSetting.values());
        model.addAttribute("values", settingService.findAll());
        model.addAttribute("accounts", accountService.findAll(AccountKind.ACCOUNT));
        model.addAttribute("taxDefaults", settingService.taxDefaults());
        model.addAttribute("vatStatuses", VatStatus.values());
        return "corpcard/settings";
    }

    @PostMapping
    public String save(@RequestParam Map<String, String> input, Principal principal, RedirectAttributes redirect) {
        settingService.save(principal.getName(), input);
        redirect.addFlashAttribute("message", "회계 설정을 저장했습니다.");
        return "redirect:/accounting/settings";
    }

    @PostMapping("/tax-defaults")
    public String saveTaxDefault(@RequestParam String accountName, @RequestParam VatStatus vatStatus,
                                 Principal principal, RedirectAttributes redirect) {
        settingService.saveTaxDefault(principal.getName(), accountName, vatStatus);
        redirect.addFlashAttribute("message", accountName + "의 부가세 기본값을 저장했습니다.");
        return "redirect:/accounting/settings";
    }
}