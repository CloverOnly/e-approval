package com.company.approval.evidence;

import com.company.approval.accounting.AccountKind;
import com.company.approval.accounting.AccountService;
import com.company.approval.common.BusinessException;
import com.company.approval.corpcard.CardTransaction;
import com.company.approval.corpcard.TransactionService;
import com.company.approval.user.User;
import com.company.approval.vendor.VendorService;
import java.security.Principal;
import java.util.List;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 직원의 내 카드 내역. 누구나 들어오지만 본인 것만 보인다. */
@Controller
@RequestMapping("/accounting/my")
public class MyCardController {

    private final TransactionService transactionService;
    private final EvidenceService evidenceService;
    private final AccountService accountService;
    private final VendorService vendorService;

    public MyCardController(TransactionService transactionService, EvidenceService evidenceService,
                            AccountService accountService, VendorService vendorService) {
        this.transactionService = transactionService;
        this.evidenceService = evidenceService;
        this.accountService = accountService;
        this.vendorService = vendorService;
    }

    @InitBinder
    public void trimBlank(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "false") boolean missing,
                       @ModelAttribute(name = "me", binding = false) User me, Model model) {
        model.addAttribute("transactions", transactionService.own(me, missing));
        model.addAttribute("missing", missing);
        model.addAttribute("missingCount", transactionService.countOwnMissing(me));
        model.addAttribute("waiting", evidenceService.ownWaiting(me));
        return "evidence/my-list";
    }

    @GetMapping("/{id:\\d+}")
    public String detail(@PathVariable Long id, Principal principal, Model model) {
        CardTransaction transaction = transactionService.view(principal.getName(), id);
        model.addAttribute("t", transaction);
        model.addAttribute("evidences", evidenceService.findByTransaction(id));
        model.addAttribute("kinds", EvidenceKind.values());
        model.addAttribute("accounts", accountService.findAll(AccountKind.ACCOUNT));
        model.addAttribute("vendorNames", vendorService.findNames());
        return "evidence/my-detail";
    }

    @PostMapping("/{id:\\d+}")
    public String update(@PathVariable Long id, @RequestParam int version, @RequestParam(required = false) String purpose,
                         @RequestParam(required = false) String vendorName, @RequestParam(required = false) String accountName,
                         Principal principal, RedirectAttributes redirect) {
        return back(id, redirect, "저장했습니다.", () -> transactionService.updateOwn(principal.getName(), id,
                new TransactionService.Detail(version, purpose, vendorName, accountName, null, null)));
    }

    @PostMapping("/{id:\\d+}/evidences")
    public String attach(@PathVariable Long id, @RequestParam EvidenceKind kind, @RequestParam List<MultipartFile> files,
                         Principal principal, RedirectAttributes redirect) {
        return back(id, redirect, "영수증을 올렸습니다.", () -> evidenceService.attach(principal.getName(), id, kind, files));
    }

    @PostMapping("/{id:\\d+}/lost")
    public String lost(@PathVariable Long id, @RequestParam(required = false) String reason, Principal principal,
                       RedirectAttributes redirect) {
        return back(id, redirect, "분실 사유를 등록했습니다.", () -> evidenceService.reportLost(principal.getName(), id, reason));
    }

    @GetMapping("/evidences/new")
    public String earlyForm(Model model) {
        return showEarlyForm(new Evidence(), model);
    }

    @PostMapping("/evidences")
    public String registerEarly(@ModelAttribute("evidence") Evidence evidence, BindingResult errors,
                                @RequestParam(required = false) MultipartFile file, Principal principal, Model model,
                                RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                boolean linked = evidenceService.registerEarly(principal.getName(), evidence, file);
                redirect.addFlashAttribute("message", linked ? "영수증을 올렸고, 맞는 카드 내역에 연결했습니다."
                        : "영수증을 올렸습니다. 카드 명세서가 등록되면 맞춰 봅니다.");
                return "redirect:/accounting/my";
            } catch (BusinessException e) {
                errors.reject("business", e.getMessage());
            }
        }
        return showEarlyForm(evidence, model);
    }

    @PostMapping("/evidences/{id:\\d+}/remove")
    public String remove(@PathVariable Long id, @RequestParam(required = false) String reason, Principal principal,
                         RedirectAttributes redirect) {
        Long transactionId = evidenceService.remove(principal.getName(), id, reason);
        redirect.addFlashAttribute("message", "영수증을 지웠습니다.");
        return "redirect:/accounting/my" + (transactionId == null ? "" : "/" + transactionId);
    }

    @GetMapping("/evidences/{id:\\d+}/file")
    public ResponseEntity<byte[]> file(@PathVariable Long id, Principal principal) {
        Evidence evidence = evidenceService.viewable(principal.getName(), id);
        return EvidenceFiles.inline(evidence, evidenceService.read(evidence));
    }

    private String showEarlyForm(Evidence evidence, Model model) {
        model.addAttribute("evidence", evidence);
        model.addAttribute("kinds", EvidenceKind.values());
        return "evidence/early-form";
    }

    private String back(Long id, RedirectAttributes redirect, String done, Runnable work) {
        try {
            work.run();
            redirect.addFlashAttribute("message", done);
        } catch (BusinessException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/accounting/my/" + id;
    }
}