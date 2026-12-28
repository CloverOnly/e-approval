package com.company.approval.line;

import com.company.approval.common.BusinessException;
import com.company.approval.document.DocumentType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 결재라인 목록과 등록 화면. /admin 아래에 있어 ADMIN만 들어올 수 있다. */
@Controller
@RequestMapping("/admin/lines")
public class LineController {

    private static final String ONE_LINE = "/{type:trip|leave|purchase|deposit|payment|transfer}";

    private final LineService lineService;

    public LineController(LineService lineService) {
        this.lineService = lineService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("lines", lineService.findAll());
        model.addAttribute("unregistered", lineService.unregisteredTypes());
        model.addAttribute("hasReceiver", lineService.hasReceiver());
        return "line/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("unregistered", lineService.unregisteredTypes());
        return showForm(null, model);
    }

    @GetMapping(ONE_LINE)
    public String edit(@PathVariable DocumentType type, Model model) {
        return showForm(lineService.find(type), model);
    }

    @PostMapping
    public String register(@ModelAttribute("line") LineForm form, BindingResult errors, RedirectAttributes redirect) {
        checkInput(errors);
        lineService.register(form);
        redirect.addFlashAttribute("message", form.getType().getLabel() + " 결재라인을 등록했습니다. 다음에 올리는 문서부터 적용됩니다.");
        return "redirect:/admin/lines";
    }

    @PostMapping(ONE_LINE)
    public String update(@PathVariable DocumentType type, @ModelAttribute("line") LineForm form, BindingResult errors,
                         RedirectAttributes redirect) {
        checkInput(errors);
        lineService.update(type, form);
        redirect.addFlashAttribute("message", type.getLabel() + " 결재라인을 고쳤습니다. 다음에 올리는 문서부터 적용됩니다.");
        return "redirect:/admin/lines";
    }

    @PostMapping(ONE_LINE + "/delete")
    public String delete(@PathVariable DocumentType type, RedirectAttributes redirect) {
        lineService.delete(type);
        redirect.addFlashAttribute("message", type.getLabel() + " 결재라인을 지웠습니다. 이제 접수한 뒤 사장님 누구나 승인할 수 있습니다.");
        return "redirect:/admin/lines";
    }

    private void checkInput(BindingResult errors) {
        if (errors.hasErrors()) {
            throw new BusinessException("신청서와 사장님 승인을 목록에서 골라주세요.");
        }
    }

    /** saved가 null이면 새로 등록하는 화면이다. */
    private String showForm(LineView saved, Model model) {
        model.addAttribute("saved", saved);
        model.addAttribute("approvers", lineService.approvers());
        return "line/form";
    }
}
