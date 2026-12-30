package com.company.approval.receipt;

import com.company.approval.corpcard.voucher.CardVoucherService;
import com.company.approval.document.DocumentSearch;
import com.company.approval.document.DocumentService;
import com.company.approval.document.DocumentView;
import com.company.approval.menu.MenuService;
import com.company.approval.paper.PaperService;
import com.company.approval.signature.SignatureService;
import com.company.approval.user.User;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 접수 화면. 접수 권한이 있는 사람만 보고 접수한다. 권한은 ReceiptService에서 확인한다. */
@Controller
@RequestMapping("/receipts")
public class ReceiptController {

    private final ReceiptService receiptService;
    private final DocumentService documentService;
    private final PaperService paperService;
    private final SignatureService signatureService;
    private final CardVoucherService cardVoucherService;
    private final MenuService menuService;

    public ReceiptController(ReceiptService receiptService, DocumentService documentService, PaperService paperService,
                             SignatureService signatureService, CardVoucherService cardVoucherService,
                             MenuService menuService) {
        this.receiptService = receiptService;
        this.documentService = documentService;
        this.paperService = paperService;
        this.signatureService = signatureService;
        this.cardVoucherService = cardVoucherService;
        this.menuService = menuService;
    }

    /** 왼쪽에 두 목록, 오른쪽에 고른 문서(id)를 보여준다. */
    @GetMapping
    public String receipts(@ModelAttribute("search") DocumentSearch search, BindingResult ignored,
                           @RequestParam(required = false) Long id, Principal principal, Model model) {
        User me = receiptService.requireReceiver(principal.getName());
        search.setPage(0);   // 두 목록이 한 화면에 있어 쪽을 나누지 않는다. 접수한 문서가 많으면 조회 조건으로 좁힌다
        model.addAttribute("waiting", documentService.searchReceiving(search));
        model.addAttribute("progress", documentService.searchReceived(search));
        model.addAttribute("types", menuService.visibleTypes());
        if (id != null) {
            addSelected(documentService.view(principal.getName(), id), me, model);
        }
        return "receipt/list";
    }

    @PostMapping("/{id}/receive")
    public String receive(@PathVariable Long id, @RequestParam int version,
                          @RequestParam(required = false) String signature,
                          Principal principal, RedirectAttributes redirect) {
        receiptService.receive(principal.getName(), id, version, signature);
        redirect.addFlashAttribute("message", "접수했습니다. 서명이 들어갔습니다.");
        return "redirect:/receipts?id=" + id;
    }

    @PostMapping("/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam int version, @RequestParam String reason,
                         Principal principal, RedirectAttributes redirect) {
        receiptService.reject(principal.getName(), id, version, reason);
        redirect.addFlashAttribute("message", "반려했습니다.");
        return "redirect:/receipts?id=" + id;
    }

    private void addSelected(DocumentView view, User me, Model model) {
        model.addAttribute("document", view.document());
        model.addAttribute("form", view.form());
        model.addAttribute("photos", view.photos());
        model.addAttribute("cardVoucher", cardVoucherService.find(view.document().getId()));
        model.addAttribute("paper", paperService.forScreen(view));
        model.addAttribute("canReceive", view.canReceive(me));
        model.addAttribute("hasSignature", signatureService.findStoredName(me.getId()) != null);
    }
}
