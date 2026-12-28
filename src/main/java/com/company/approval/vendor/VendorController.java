package com.company.approval.vendor;

import com.company.approval.common.BusinessException;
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

/** "회계" 메뉴의 거래처 목록과 등록 화면. /admin 아래에 있어 ADMIN만 들어올 수 있다. */
@Controller
@RequestMapping("/admin/vendors")
public class VendorController {

    private final VendorService vendorService;

    public VendorController(VendorService vendorService) {
        this.vendorService = vendorService;
    }

    /** 앞뒤 빈칸을 지우고, 빈칸으로 보낸 글자는 null로 바꾼다. */
    @InitBinder
    public void trimBlank(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q, Model model) {
        model.addAttribute("q", q);
        model.addAttribute("vendors", vendorService.search(q));
        return "vendor/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("vendor", new Vendor());
        return "vendor/form";
    }

    @GetMapping("/{id:\\d+}")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("vendor", vendorService.getById(id));
        return "vendor/form";
    }

    @PostMapping
    public String add(@Validated @ModelAttribute("vendor") Vendor vendor, BindingResult errors,
                      RedirectAttributes redirect) {
        vendor.setId(null);
        return save(vendor, errors, () -> vendorService.add(vendor), "거래처를 등록했습니다.", redirect);
    }

    @PostMapping("/{id:\\d+}")
    public String update(@PathVariable Long id, @Validated @ModelAttribute("vendor") Vendor vendor,
                         BindingResult errors, RedirectAttributes redirect) {
        vendor.setId(id);
        return save(vendor, errors, () -> vendorService.update(vendor), "거래처를 고쳤습니다.", redirect);
    }

    @PostMapping("/{id:\\d+}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        vendorService.delete(id);
        redirect.addFlashAttribute("message", "거래처를 지웠습니다.");
        return "redirect:/admin/vendors";
    }

    /** 잘못 쓴 곳이 있으면 쓰던 내용을 그대로 둔 채 이유를 보여준다. */
    private String save(Vendor vendor, BindingResult errors, Runnable work, String done, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                work.run();
                redirect.addFlashAttribute("message", done);
                return "redirect:/admin/vendors";
            } catch (BusinessException e) {
                errors.reject("business", e.getMessage());
            }
        }
        return "vendor/form";
    }
}
