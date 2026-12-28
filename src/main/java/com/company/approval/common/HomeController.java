package com.company.approval.common;

import com.company.approval.corpcard.TransactionService;
import com.company.approval.document.DocumentService;
import com.company.approval.document.DocumentStatus;
import com.company.approval.notice.NoticeService;
import com.company.approval.user.User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

@Controller
public class HomeController {

    private static final int RECENT_LIMIT = 5;
    private static final int NOTICE_LIMIT = 10;
    /** 최근 접수 대기, 최근 결재 요청, 내 문서 최근 결재 현황을 숨긴다. 다시 보이게 하려면 true로 바꾼다. */
    private static final boolean SHOW_RECENT_DOCUMENTS = false;
    private final DocumentService documentService;
    private final TransactionService transactionService;
    private final NoticeService noticeService;

    public HomeController(DocumentService documentService, TransactionService transactionService,
                          NoticeService noticeService) {
        this.documentService = documentService;
        this.transactionService = transactionService;
        this.noticeService = noticeService;
    }

    @GetMapping("/")
    public String home(@ModelAttribute(name = "me", binding = false) User me, Model model) {
        var counts = documentService.ownStatusCounts(me);
        model.addAttribute("draftCount", counts.getOrDefault(DocumentStatus.DRAFT, 0L));
        model.addAttribute("rejectedCount", counts.getOrDefault(DocumentStatus.REJECTED, 0L));
        model.addAttribute("progressCount", counts.getOrDefault(DocumentStatus.RECEIVING, 0L)
                + counts.getOrDefault(DocumentStatus.PENDING, 0L));
        model.addAttribute("thisMonthCount", documentService.countSubmittedThisMonth(me));
        model.addAttribute("notices", noticeService.latest(NOTICE_LIMIT));
        model.addAttribute("showRecentDocuments", SHOW_RECENT_DOCUMENTS);
        if (SHOW_RECENT_DOCUMENTS) {
            model.addAttribute("recentSubmitted", documentService.recentSubmitted(me, RECENT_LIMIT));
            model.addAttribute("recentReceiving", documentService.recentReceiving(me, RECENT_LIMIT));
            model.addAttribute("recentWaiting", documentService.recentWaiting(me, RECENT_LIMIT));
        }
        model.addAttribute("cardRequestCount", transactionService.countOwnRequests(me));
        return "home";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }
}
