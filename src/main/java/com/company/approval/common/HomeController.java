package com.company.approval.common;

import com.company.approval.corpcard.TransactionService;
import com.company.approval.document.DocumentService;
import com.company.approval.document.DocumentStatus;
import com.company.approval.user.User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

@Controller
public class HomeController {

    private static final int RECENT_LIMIT = 5;
    private static final int CHART_MONTHS = 12;
    private final DocumentService documentService;
    private final TransactionService transactionService;

    public HomeController(DocumentService documentService, TransactionService transactionService) {
        this.documentService = documentService;
        this.transactionService = transactionService;
    }

    @GetMapping("/")
    public String home(@ModelAttribute(name = "me", binding = false) User me, Model model) {
        var counts = documentService.ownStatusCounts(me);
        model.addAttribute("draftCount", counts.getOrDefault(DocumentStatus.DRAFT, 0L));
        model.addAttribute("rejectedCount", counts.getOrDefault(DocumentStatus.REJECTED, 0L));
        model.addAttribute("progressCount", counts.getOrDefault(DocumentStatus.RECEIVING, 0L)
                + counts.getOrDefault(DocumentStatus.PENDING, 0L));
        var monthly = documentService.monthlySubmitted(me, CHART_MONTHS);
        model.addAttribute("monthly", monthly);
        model.addAttribute("thisMonthCount", monthly.getLast().total());
        // 가장 긴 막대의 기준. 문서가 하나도 없을 때 0으로 나누지 않게 1부터 시작한다
        model.addAttribute("monthlyMax", monthly.stream().mapToLong(m -> m.total()).reduce(1, Math::max));
        model.addAttribute("recentSubmitted", documentService.recentSubmitted(me, RECENT_LIMIT));
        model.addAttribute("recentReceiving", documentService.recentReceiving(me, RECENT_LIMIT));
        model.addAttribute("recentWaiting", documentService.recentWaiting(me, RECENT_LIMIT));
        model.addAttribute("cardRequestCount", transactionService.countOwnRequests(me));
        return "home";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }
}
