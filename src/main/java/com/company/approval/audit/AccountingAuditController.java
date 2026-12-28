package com.company.approval.audit;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 회계 이력. ADMIN만 들어올 수 있다. */
@Controller
public class AccountingAuditController {

    /** 기록에 쓰는 이름과 화면에 보여줄 말. */
    public static final Map<String, String> TYPES = Map.of("VOUCHER", "전표", "CARD", "법인카드", "STATEMENT", "명세서",
            "TRANSACTION", "카드 내역", "EVIDENCE", "증빙", "SETTING", "회계 설정", "PERIOD", "월 마감", "EXPORT", "제출자료");

    private final AccountingAuditService auditService;

    public AccountingAuditController(AccountingAuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping("/accounting/audit")
    public String list(@RequestParam(defaultValue = "") String type, @RequestParam(defaultValue = "0") int page, Model model) {
        int current = Math.max(0, page);
        List<AccountingAuditLog> found = auditService.page(TYPES.containsKey(type) ? type : null, current);
        boolean hasNext = found.size() > AccountingAuditService.PAGE_SIZE;
        model.addAttribute("logs", hasNext ? found.subList(0, AccountingAuditService.PAGE_SIZE) : found);
        model.addAttribute("hasNext", hasNext);
        model.addAttribute("page", current);
        model.addAttribute("type", type);
        model.addAttribute("types", TYPES);
        return "corpcard/audit";
    }
}