package com.company.approval.notice;

import com.company.approval.user.User;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 공지사항 목록, 읽기, 작성 화면. */
@Controller
@RequestMapping("/notices")
public class NoticeController {

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    /** 화면에서 보낸 값 중 제목과 내용만 받는다. */
    @InitBinder("notice")
    public void onlyTitleAndContent(WebDataBinder binder) {
        binder.setAllowedFields("title", "content");
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "0") int page, Model model) {
        int current = Math.max(0, page);
        model.addAttribute("page", current);
        model.addAttribute("result", noticeService.page(current));
        return "notice/list";
    }

    @GetMapping("/{id:\\d+}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("notice", noticeService.getById(id));
        return "notice/detail";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("notice", new Notice());
        return "notice/form";
    }

    @GetMapping("/{id:\\d+}/edit")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("notice", noticeService.getById(id));
        return "notice/form";
    }

    @PostMapping
    public String add(@ModelAttribute(name = "me", binding = false) User me,
                      @Validated @ModelAttribute("notice") Notice notice, BindingResult errors,
                      RedirectAttributes redirect) {
        if (errors.hasErrors()) {
            return "notice/form";
        }
        noticeService.add(me, notice);
        redirect.addFlashAttribute("message", "공지사항을 등록했습니다.");
        return "redirect:/";
    }

    @PostMapping("/{id:\\d+}")
    public String update(@PathVariable Long id, @Validated @ModelAttribute("notice") Notice notice,
                         BindingResult errors, RedirectAttributes redirect) {
        notice.setId(id);
        if (errors.hasErrors()) {
            return "notice/form";
        }
        noticeService.update(notice);
        redirect.addFlashAttribute("message", "공지사항을 고쳤습니다.");
        return "redirect:/notices/" + id;
    }

    @PostMapping("/{id:\\d+}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        noticeService.delete(id);
        redirect.addFlashAttribute("message", "공지사항을 지웠습니다.");
        return "redirect:/notices";
    }
}
