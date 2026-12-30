package com.company.approval.settlement;

import com.company.approval.accounting.AccountKind;
import com.company.approval.corpcard.TransactionService;
import com.company.approval.user.UserService;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.time.YearMonth;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

/** 월 지출 정산 화면. 계정과목 화면과 주소를 함께 쓰고 view=settlement일 때만 여기로 온다. */
@Controller
public class SettlementController {

    private final SettlementService settlementService;
    private final TransactionService transactionService;
    private final UserService userService;

    public SettlementController(SettlementService settlementService, TransactionService transactionService,
                                UserService userService) {
        this.settlementService = settlementService;
        this.transactionService = transactionService;
        this.userService = userService;
    }

    @GetMapping(path = "/admin/accounts", params = "view=settlement")
    public String settlement(@ModelAttribute("search") ReconcileSearch search, BindingResult ignored,
                             HttpServletRequest request, Principal principal, Model model) {
        // 처음 열면 거래가 있는 최근 달을 보여준다. 사용일을 비워 조회하면 전체 기간이다
        if (request.getParameter("from") == null && request.getParameter("to") == null) {
            YearMonth month = transactionService.latestMonth();
            search.setFrom(month.atDay(1));
            search.setTo(month.atEndOfMonth());
        }
        model.addAttribute("kind", AccountKind.ACCOUNT);
        model.addAttribute("matches", VoucherMatch.values());
        // 관리자도 이 화면에 들어오지만 카드 내역은 회계 담당자만 본다
        if (userService.getByLoginId(principal.getName()).isAccountant()) {
            model.addAttribute("result", settlementService.reconcile(principal.getName(), search));
            model.addAttribute("cardHolders", settlementService.cardHolders(principal.getName()));
        }
        return "accounting/accounts";
    }
}
