package com.company.approval.admin;

import com.company.approval.common.BusinessException;
import com.company.approval.leave.LeaveMapper;
import com.company.approval.user.UserForm;
import com.company.approval.user.UserService;
import java.security.Principal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** ADMIN만 들어올 수 있다. 주소별 권한은 SecurityConfig에 있다. */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final LeaveMapper leaveMapper;

    public AdminController(UserService userService, LeaveMapper leaveMapper) {
        this.userService = userService;
        this.leaveMapper = leaveMapper;
    }

    @GetMapping
    public String admin(Model model) {
        model.addAttribute("users", userService.findAll());
        model.addAttribute("holidays", leaveMapper.findHolidays());
        model.addAttribute("year", LocalDate.now().getYear());
        return "admin";
    }

    @PostMapping("/users")
    public String createUser(@ModelAttribute UserForm form, RedirectAttributes redirect) {
        userService.create(form);
        redirect.addFlashAttribute("message", "계정을 만들었습니다. 첫 로그인 때 비밀번호를 바꾸게 됩니다.");
        return "redirect:/admin";
    }

    @PostMapping("/users/{id}")
    public String updateUser(@PathVariable Long id, @ModelAttribute UserForm form, Principal principal,
                             RedirectAttributes redirect) {
        userService.update(principal.getName(), id, form);
        redirect.addFlashAttribute("message", "계정을 고쳤습니다.");
        return "redirect:/admin";
    }

    @PostMapping("/holidays")
    public String addHoliday(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                             @RequestParam String name) {
        if (name.isBlank() || name.length() > 50) {
            throw new BusinessException("공휴일 이름을 50자 안으로 입력해주세요.");
        }
        leaveMapper.saveHoliday(date, name.strip());
        return "redirect:/admin#holidays";
    }

    @PostMapping("/holidays/delete")
    public String deleteHoliday(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        leaveMapper.deleteHoliday(date);
        return "redirect:/admin#holidays";
    }
}
