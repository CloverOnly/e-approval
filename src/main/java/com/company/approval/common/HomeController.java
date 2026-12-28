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
