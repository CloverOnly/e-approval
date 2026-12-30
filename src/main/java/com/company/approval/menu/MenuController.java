package com.company.approval.menu;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 메뉴 관리 화면. /admin 아래에 있어 ADMIN만 들어올 수 있다. 숨긴 메뉴는 CommonModelAdvice가 넣어 준다. */
@Controller
@RequestMapping("/admin/menus")
public class MenuController {

    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("groups", Arrays.stream(MenuItem.values())
                .collect(Collectors.groupingBy(MenuItem::getGroup, LinkedHashMap::new, Collectors.toList())));
        return "menu/list";
    }

    /** 체크를 모두 풀면 shown이 오지 않는다. */
    @PostMapping
    public String save(@RequestParam(required = false) List<MenuItem> shown, RedirectAttributes redirect) {
        menuService.showOnly(shown == null ? List.of() : shown);
        redirect.addFlashAttribute("message", "메뉴 표시를 저장했습니다.");
        return "redirect:/admin/menus";
    }
}
