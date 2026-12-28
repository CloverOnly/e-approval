package com.company.approval.corpcard.voucher;

import com.company.approval.common.BusinessException;
import com.company.approval.corpcard.CorporateCard;
import com.company.approval.corpcard.CorporateCardService;
import com.company.approval.corpcard.TransactionService;
import java.security.Principal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 회계전표. 전표의 내용과 결재는 기존 문서 화면을 그대로 쓴다. */
@Controller
@RequestMapping("/accounting/vouchers")
public class CardVoucherController {

    private final CardVoucherService voucherService;
    private final TransactionService transactionService;
    private final CorporateCardService cardService;

    public CardVoucherController(CardVoucherService voucherService, TransactionService transactionService,
                                 CorporateCardService cardService) {
        this.voucherService = voucherService;
        this.transactionService = transactionService;
        this.cardService = cardService;
    }

    @InitBinder
    public void trimBlank(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String list(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month, Model model) {
        YearMonth shown = month == null ? transactionService.latestMonth() : month;
        model.addAttribute("month", shown);
        model.addAttribute("vouchers", voucherService.search(shown));
        model.addAttribute("issuers", cardService.findAll().stream().map(CorporateCard::getIssuer).distinct().toList());
        return "corpcard/vouchers";
    }

    @PostMapping
    public String create(@RequestParam(required = false) List<Long> ids, @RequestParam(defaultValue = "ONE") VoucherGrouping grouping,
                         @RequestParam(required = false) String returnTo, Principal principal, RedirectAttributes redirect) {
        try {
            List<Long> documents = voucherService.create(principal.getName(), ids, grouping);
            if (documents.size() == 1) {
                redirect.addFlashAttribute("message", "전표 초안을 만들었습니다. 확인하고 결재를 올려주세요.");
                return editPage(documents.getFirst());
            }
            redirect.addFlashAttribute("message", "전표 초안 " + documents.size() + "장을 만들었습니다. 하나씩 확인하고 결재를 올려주세요.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        boolean safe = returnTo != null && returnTo.matches("/accounting/(transactions|evidences)(\\?[^\\r\\n{}]*)?");
        return "redirect:" + (safe ? returnTo : "/accounting/vouchers");
    }

    @PostMapping("/payment")
    public String payment(@RequestParam(required = false) String issuer, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paidOn,
                          @RequestParam(required = false) String amount, Principal principal, RedirectAttributes redirect) {
        String digits = amount == null ? "" : amount.replaceAll("[,\\s원]", "");
        if (!digits.matches("[0-9]{1,11}")) {
            throw new BusinessException("나간 금액을 숫자로 입력해주세요.");
        }
        Long id = voucherService.createPayment(principal.getName(), issuer, paidOn, Long.parseLong(digits));
        redirect.addFlashAttribute("message", "카드대금 전표 초안을 만들었습니다. 확인하고 결재를 올려주세요.");
        return editPage(id);
    }

    @PostMapping("/{id:\\d+}/release")
    public String release(@PathVariable Long id, @RequestParam(required = false) String reason, Principal principal, RedirectAttributes redirect) {
        voucherService.release(principal.getName(), id, reason);
        redirect.addFlashAttribute("message", "초안을 버렸습니다. 필요하면 다시 만들어주세요.");
        return "redirect:/accounting/vouchers";
    }

    @PostMapping("/{id:\\d+}/reverse")
    public String reverse(@PathVariable Long id, @RequestParam(required = false) String reason, Principal principal, RedirectAttributes redirect) {
        Long reversalId = voucherService.reverse(principal.getName(), id, reason);
        redirect.addFlashAttribute("message", "취소 전표 초안을 만들었습니다. 승인되면 카드 내역으로 전표를 다시 만들 수 있습니다.");
        return editPage(reversalId);
    }

    private String editPage(Long documentId) {
        return "redirect:/documents/transfer/" + documentId + "/edit";
    }
}