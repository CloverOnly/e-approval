package com.company.approval.approval;

import com.company.approval.document.DocumentSearch;
import com.company.approval.document.DocumentService;
import com.company.approval.document.DocumentStatus;
import com.company.approval.menu.MenuService;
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

/** 사장님 결재 화면. */
@Controller
@RequestMapping("/approvals")
public class ApprovalController {

    private final ApprovalService approvalService;
    private final DocumentService documentService;
    private final MenuService menuService;

    public ApprovalController(ApprovalService approvalService, DocumentService documentService,
                              MenuService menuService) {
        this.approvalService = approvalService;
        this.documentService = documentService;
        this.menuService = menuService;
    }

    @GetMapping
    public String waiting(@ModelAttribute("search") DocumentSearch search, BindingResult ignored,
                          Principal principal, Model model) {
        search.setStatus(DocumentStatus.PENDING);
        return list(search, false, principal, model);
    }

    @GetMapping("/done")
    public String done(@ModelAttribute("search") DocumentSearch search, BindingResult ignored,
                       Principal principal, Model model) {
        search.setStatus(null);
        return list(search, true, principal, model);
    }

    @PostMapping("/{id}/approve")
    public String approve(@PathVariable Long id, @RequestParam int version,
                          @RequestParam(required = false) String signature,
                          Principal principal, RedirectAttributes redirect) {
        approvalService.approve(principal.getName(), id, version, signature);
        redirect.addFlashAttribute("message", "승인했습니다. 서명이 들어갔습니다.");
        return "redirect:/documents/" + id;
    }

    @PostMapping("/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam int version, @RequestParam String reason,
                         Principal principal, RedirectAttributes redirect) {
        approvalService.reject(principal.getName(), id, version, reason);
        redirect.addFlashAttribute("message", "반려했습니다.");
        return "redirect:/documents/" + id;
    }

    private String list(DocumentSearch search, boolean done, Principal principal, Model model) {
        model.addAttribute("result", done
                ? documentService.search(principal.getName(), search, true)
                : documentService.searchWaiting(principal.getName(), search));
        model.addAttribute("types", menuService.visibleTypes());
        model.addAttribute("done", done);
        return "approval/list";
    }
}
