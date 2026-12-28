package com.company.approval.card;

import com.company.approval.user.UserService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

/** 관리자가 직원의 인사카드를 본다. 고치는 것은 본인만 한다. /admin 아래라서 ADMIN만 들어올 수 있다. */
@Controller
@RequestMapping("/admin/users/{id:\\d+}")
public class AdminCardController {

    private final UserService userService;
    private final EmployeeCardService cardService;

    public AdminCardController(UserService userService, EmployeeCardService cardService) {
        this.userService = userService;
        this.cardService = cardService;
    }

    @GetMapping("/card")
    public String card(@PathVariable Long id, Model model) {
        model.addAttribute("owner", userService.getById(id));
        model.addAttribute("card", cardService.load(id));
        model.addAttribute("hasPhoto", cardService.hasPhoto(id));
        return "admin-card";
    }

    @GetMapping("/photo")
    public ResponseEntity<byte[]> photo(@PathVariable Long id) {
        byte[] image = cardService.readPhoto(id);
        return image == null ? ResponseEntity.notFound().build()
                : ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(image);
    }
}
