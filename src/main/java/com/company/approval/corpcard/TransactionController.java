package com.company.approval.corpcard;

import com.company.approval.accounting.AccountKind;
import com.company.approval.accounting.AccountService;
import com.company.approval.common.BusinessException;
import com.company.approval.document.DocumentStatus;
import com.company.approval.evidence.EvidenceKind;
import com.company.approval.evidence.EvidenceService;
import com.company.approval.user.UserService;
import com.company.approval.vendor.VendorService;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 회계 담당자의 카드 이용내역과 증빙자료 화면. 두 화면은 같은 검색 조건을 쓴다. */
@Controller
@RequestMapping("/accounting")
public class TransactionController {

    private final TransactionService transactionService;
    private final EvidenceService evidenceService;
    private final CorporateCardService cardService;
    private final AccountService accountService;
    private final VendorService vendorService;
    private final UserService userService;

    public TransactionController(TransactionService transactionService, EvidenceService evidenceService,
                                 CorporateCardService cardService, AccountService accountService,
                                 VendorService vendorService, UserService userService) {
        this.transactionService = transactionService;
        this.evidenceService = evidenceService;
        this.cardService = cardService;
        this.accountService = accountService;
        this.vendorService = vendorService;
        this.userService = userService;
    }

    @InitBinder
    public void trimBlank(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping("/transactions")
    public String transactions(@ModelAttribute("search") TransactionSearch search, BindingResult ignored,
                               HttpServletRequest request, Model model) {
        addList(search, request, model);
        return "corpcard/transactions";
    }

    @GetMapping("/evidences")
    public String evidences(@ModelAttribute("search") TransactionSearch search, BindingResult ignored,
                            HttpServletRequest request, Principal principal, Model model) {
        addList(search, request, model);
        model.addAttribute("byUser", transactionService.summaryByUser(search));
        model.addAttribute("waiting", evidenceService.allWaiting(principal.getName()));
        return "evidence/list";
    }

    private void addList(TransactionSearch search, HttpServletRequest request, Model model) {
        // 주소에 달이 없으면 최근 달을 보여준다. 달을 비워 찾으면 전체 기간이다
        if (request.getParameter("month") == null) {
            search.setMonth(transactionService.latestMonth());
        }
        int count = transactionService.count(search);
        model.addAttribute("transactions", transactionService.search(search));
        model.addAttribute("summary", transactionService.summary(search));
        model.addAttribute("hasNext", search.getOffset() + TransactionSearch.PAGE_SIZE < count);
        model.addAttribute("path", request.getServletPath());
        model.addAttribute("returnTo", search.pageLink(request.getServletPath(), search.getPage()));
        var cards = cardService.findAll();
        model.addAttribute("cards", cards);
        model.addAttribute("issuers", cards.stream().map(CorporateCard::getIssuer).distinct().toList());
        model.addAttribute("users", userService.findAll());
        model.addAttribute("evidenceKinds", EvidenceKind.values());
        model.addAttribute("evidenceStatuses", EvidenceStatus.values());
        model.addAttribute("proofStatuses", ProofStatus.values());
        model.addAttribute("vatStatuses", VatStatus.values());
        model.addAttribute("checks", TransactionCheck.values());
        model.addAttribute("documentStatuses", DocumentStatus.values());
        model.addAttribute("accounts", accountService.findAll(AccountKind.ACCOUNT));
    }

    @GetMapping("/transactions/{id:\\d+}")
    public String detail(@PathVariable Long id, Principal principal, Model model) {
        CardTransaction transaction = transactionService.view(principal.getName(), id);
        model.addAttribute("t", transaction);
        model.addAttribute("evidences", evidenceService.findByTransaction(id));
        model.addAttribute("candidates", transaction.isEvidenceNeeded() ? evidenceService.candidates(transaction) : List.of());
        model.addAttribute("waiting", transaction.isEvidenceNeeded() ? evidenceService.allWaiting(principal.getName()) : List.of());
        model.addAttribute("history", transactionService.history(id));
        model.addAttribute("kinds", EvidenceKind.values());
        model.addAttribute("accounts", accountService.findAll(AccountKind.ACCOUNT));
        model.addAttribute("vendorNames", vendorService.findNames());
        return "corpcard/transaction";
    }

    // ---------- 여러 건 ----------

    @PostMapping("/transactions/assign")
    public String assign(@RequestParam(required = false) List<Long> ids, @RequestParam(required = false) Long userId,
                         @RequestParam(required = false) String accountName, @RequestParam(required = false) VatStatus vatStatus,
                         @RequestParam(required = false) ProofStatus proofStatus,
                         @RequestParam(defaultValue = "false") boolean useSuggestion,
                         @RequestParam(required = false) String returnTo, Principal principal, RedirectAttributes redirect) {
        return backToList(returnTo, redirect, "%d건을 바꿨습니다."::formatted, () -> transactionService.assign(principal.getName(), ids,
                new TransactionService.Assignment(userId, accountName, vatStatus, proofStatus, useSuggestion)));
    }

    @PostMapping("/evidences/request")
    public String request(@RequestParam(required = false) List<Long> ids, @RequestParam(required = false) String message,
                          @RequestParam(required = false) String returnTo, Principal principal, RedirectAttributes redirect) {
        return backToList(returnTo, redirect, "%d건의 영수증 제출을 요청했습니다."::formatted,
                () -> evidenceService.requestSubmission(principal.getName(), ids, message));
    }

    @PostMapping("/evidences/review")
    public String review(@RequestParam(required = false) List<Long> ids, @RequestParam(required = false) String returnTo,
                         Principal principal, RedirectAttributes redirect) {
        return backToList(returnTo, redirect, "%d건의 검토를 마쳤습니다."::formatted,
                () -> evidenceService.review(principal.getName(), ids));
    }

    // ---------- 한 건 ----------

    @PostMapping("/transactions/{id:\\d+}")
    public String update(@PathVariable Long id, @RequestParam int version, @RequestParam(required = false) String purpose,
                         @RequestParam(required = false) String vendorName, @RequestParam(required = false) String accountName,
                         @RequestParam(required = false) String supplyAmount, @RequestParam(required = false) String vatAmount,
                         Principal principal, RedirectAttributes redirect) {
        return back(id, redirect, "저장했습니다.", () -> transactionService.update(principal.getName(), id,
                new TransactionService.Detail(version, purpose, vendorName, accountName, won(supplyAmount), won(vatAmount))));
    }

    @PostMapping("/transactions/{id:\\d+}/link")
    public String link(@PathVariable Long id, @RequestParam Long evidenceId, Principal principal, RedirectAttributes redirect) {
        return back(id, redirect, "영수증을 연결했습니다.", () -> evidenceService.link(principal.getName(), id, evidenceId));
    }

    @PostMapping("/transactions/{id:\\d+}/unlink")
    public String unlink(@PathVariable Long id, @RequestParam Long evidenceId, @RequestParam(required = false) String reason,
                         Principal principal, RedirectAttributes redirect) {
        return back(id, redirect, "영수증 연결을 풀었습니다.", () -> evidenceService.unlink(principal.getName(), evidenceId, reason));
    }

    @PostMapping("/transactions/{id:\\d+}/supplement")
    public String supplement(@PathVariable Long id, @RequestParam(required = false) String message, Principal principal,
                             RedirectAttributes redirect) {
        return back(id, redirect, "보완을 요청했습니다.", () -> evidenceService.requestSupplement(principal.getName(), id, message));
    }

    @PostMapping("/transactions/{id:\\d+}/review")
    public String reviewOne(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        return back(id, redirect, "검토를 마쳤습니다.", () -> evidenceService.review(principal.getName(), List.of(id)));
    }

    private String back(Long id, RedirectAttributes redirect, String done, Runnable work) {
        try {
            work.run();
            redirect.addFlashAttribute("message", done);
        } catch (BusinessException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/accounting/transactions/" + id;
    }

    /** 처리한 뒤 보던 검색 결과로 돌아간다. 밖의 주소로 보내지 않게 회계 주소만 받는다. */
    private String backToList(String returnTo, RedirectAttributes redirect, IntFunction<String> done, Supplier<Integer> work) {
        try {
            redirect.addFlashAttribute("message", done.apply(work.get()));
        } catch (BusinessException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        boolean safe = returnTo != null && returnTo.matches("/accounting/(transactions|evidences)(\\?[^\\r\\n{}]*)?");
        return "redirect:" + (safe ? returnTo : "/accounting/transactions");
    }

    private Long won(String text) {
        if (text == null) {
            return null;
        }
        String digits = text.replaceAll("[,\\s원-]", "");
        if (!digits.matches("[0-9]{1,11}")) {
            throw new BusinessException("금액을 숫자로 입력해주세요.");
        }
        return Long.valueOf(digits);
    }
}