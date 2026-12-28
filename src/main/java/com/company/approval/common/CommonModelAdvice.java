package com.company.approval.common;

import com.company.approval.corpcard.TransactionService;
import com.company.approval.document.DocumentService;
import com.company.approval.document.DocumentType;
import com.company.approval.receipt.ReceiptService;
import com.company.approval.user.User;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** 모든 화면의 메뉴에 필요한 값을 넣는다. */
@ControllerAdvice
public class CommonModelAdvice {

    private final DocumentService documentService;
    private final ReceiptService receiptService;
    private final TransactionService transactionService;
    private final Formats formats;

    public CommonModelAdvice(DocumentService documentService, ReceiptService receiptService,
                             TransactionService transactionService, Formats formats) {
        this.documentService = documentService;
        this.receiptService = receiptService;
        this.transactionService = transactionService;
        this.formats = formats;
    }

    @ModelAttribute
    public void addCommonValues(HttpServletRequest request, Model model) {
        User me = (User) request.getAttribute(CurrentUserInterceptor.ATTRIBUTE);
        model.addAttribute("fmt", formats);
        if (me != null) {
            model.addAttribute("me", me);
            model.addAttribute("menuTypes", DocumentType.visibleTypes());
            model.addAttribute("waitingCount", me.isCeo() ? documentService.countPending(me.getId()) : 0);
            model.addAttribute("receivingCount", me.isReceiver() ? receiptService.countWaiting() : 0);
            model.addAttribute("cardMissingCount", transactionService.countOwnMissing(me));
        }
    }
}
