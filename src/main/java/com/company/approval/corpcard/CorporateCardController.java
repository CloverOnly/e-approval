package com.company.approval.corpcard;

import com.company.approval.common.BusinessException;
import com.company.approval.user.UserService;
import java.security.Principal;
import java.time.LocalDate;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.format.annotation.DateTimeFormat;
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

/** 법인카드 관리. ADMIN만 들어올 수 있다. */
@Controller
@RequestMapping("/accounting/cards")
public class CorporateCardController {

    private final CorporateCardService cardService;
    private final UserService userService;

    public CorporateCardController(CorporateCardService cardService, UserService userService) {
        this.cardService = cardService;
        this.userService = userService;
    }

    @InitBinder
    public void trimBlank(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("cards", cardService.findAll());
        return "corpcard/cards";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        return form(new CorporateCard(), model);
    }

    @GetMapping("/{id:\\d+}")
    public String edit(@PathVariable Long id, Model model) {
        return form(cardService.getById(id), model);
    }

    @PostMapping
    public String add(@Validated @ModelAttribute("card") CorporateCard card, BindingResult errors, Principal principal,
                      Model model, RedirectAttributes redirect) {
        card.setId(null);
        return save(card, errors, () -> cardService.add(principal.getName(), card), model, redirect);
    }

    @PostMapping("/{id:\\d+}")
    public String update(@PathVariable Long id, @Validated @ModelAttribute("card") CorporateCard card, BindingResult errors,
                         Principal principal, Model model, RedirectAttributes redirect) {
        card.setId(id);
        return save(card, errors, () -> cardService.update(principal.getName(), card), model, redirect);
    }

    @PostMapping("/{id:\\d+}/holder")
    public String changeHolder(@PathVariable Long id, @RequestParam(required = false) Long userId,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startedOn,
                               Principal principal, RedirectAttributes redirect) {
        try {
            cardService.changeHolder(principal.getName(), id, userId, startedOn);
            redirect.addFlashAttribute("message", "담당자를 바꿨습니다.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/accounting/cards/" + id;
    }

    private String save(CorporateCard card, BindingResult errors, Runnable work, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                work.run();
                redirect.addFlashAttribute("message", "카드를 저장했습니다.");
                return "redirect:/accounting/cards/" + card.getId();
            } catch (BusinessException e) {
                errors.reject("business", e.getMessage());
            }
        }
        return form(card, model);
    }

    private String form(CorporateCard card, Model model) {
        model.addAttribute("card", card);
        model.addAttribute("cardTypes", CardType.values());
        if (card.getId() != null) {
            model.addAttribute("holders", cardService.holders(card.getId()));
            model.addAttribute("users", userService.findAll().stream().filter(user -> user.isEnabled()).toList());
        }
        return "corpcard/card-form";
    }
}