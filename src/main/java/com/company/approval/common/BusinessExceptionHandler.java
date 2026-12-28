package com.company.approval.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 업무 규칙 오류가 나면 원래 보던 메뉴로 돌려보내고 이유를 보여준다. */
@ControllerAdvice
public class BusinessExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public String handle(BusinessException e, HttpServletRequest request, RedirectAttributes redirect) {
        redirect.addFlashAttribute("error", e.getMessage());
        String path = CurrentUserInterceptor.pathOf(request);
        for (String menu : new String[] {"/admin/lines", "/admin/accounts", "/admin/counter-accounts",
                "/admin/vendors", "/admin", "/profile", "/notices", "/approvals", "/receipts", "/accounting/my", "/accounting/cards",
                "/accounting/transactions", "/accounting/statements", "/accounting/evidences", "/accounting/vouchers",
                "/accounting/periods", "/accounting/exports", "/accounting/settings"}) {
            if (path.startsWith(menu)) {
                return "redirect:" + menu;
            }
        }
        return "redirect:/documents";
    }
}
