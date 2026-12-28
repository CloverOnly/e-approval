package com.company.approval.user;

import com.company.approval.card.EmployeeCard;
import com.company.approval.card.EmployeeCardService;
import com.company.approval.common.BusinessException;
import com.company.approval.signature.SignatureService;
import java.security.Principal;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/profile")
public class ProfileController {

    private final UserService userService;
    private final SignatureService signatureService;
    private final EmployeeCardService cardService;

    public ProfileController(UserService userService, SignatureService signatureService,
                             EmployeeCardService cardService) {
        this.userService = userService;
        this.signatureService = signatureService;
        this.cardService = cardService;
    }

    /** 인사카드의 빈칸만 null로 바꾼다. 비밀번호는 앞뒤 빈칸도 그대로 두어야 해서 "card"로 좁힌다. */
    @InitBinder("card")
    public void trimBlank(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String profile(Principal principal, Model model) {
        User user = userService.getByLoginId(principal.getName());
        return showProfile(user, cardService.load(user.getId()), model);
    }

    @PostMapping("/card")
    public String saveCard(@Validated @ModelAttribute("card") EmployeeCard card, BindingResult errors,
                           @RequestParam(required = false) MultipartFile photo, Principal principal,
                           Model model, RedirectAttributes redirect) {
        User user = userService.getByLoginId(principal.getName());
        if (!errors.hasErrors()) {
            try {
                cardService.save(user.getId(), card, photo);
                redirect.addFlashAttribute("message", "인사카드를 저장했습니다.");
                return "redirect:/profile";
            } catch (BusinessException e) {
                errors.reject("business", e.getMessage());
            }
        }
        return showProfile(user, card, model);
    }

    /** 로그인한 본인의 사진만 보여준다. 관리자가 보는 주소는 AdminCardController에 따로 있다. */
    @GetMapping("/photo")
    public ResponseEntity<byte[]> myPhoto(Principal principal) {
        User user = userService.getByLoginId(principal.getName());
        byte[] image = cardService.readPhoto(user.getId());
        return image == null ? ResponseEntity.notFound().build()
                : ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(image);
    }

    @PostMapping("/password")
    public String changePassword(@RequestParam String current, @RequestParam String next,
                                 @RequestParam String nextAgain, Principal principal,
                                 RedirectAttributes redirect) {
        try {
            userService.changePassword(principal.getName(), current, next, nextAgain);
            redirect.addFlashAttribute("message", "비밀번호를 바꿨습니다.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("passwordError", e.getMessage());   // 비밀번호 창 안에 보여준다
        }
        return "redirect:/profile";
    }

    @PostMapping("/signature")
    public String saveSignature(@RequestParam String signature, Principal principal, RedirectAttributes redirect) {
        User user = userService.getByLoginId(principal.getName());
        signatureService.register(user.getId(), signature);
        redirect.addFlashAttribute("message", "서명을 등록했습니다.");
        return "redirect:/profile";
    }

    /** 로그인한 본인의 서명만 보여준다. 다른 사람의 번호를 받는 주소는 만들지 않는다. */
    @GetMapping("/signature")
    public ResponseEntity<byte[]> mySignature(Principal principal) {
        User user = userService.getByLoginId(principal.getName());
        byte[] image = signatureService.read(user.getId());
        return image == null ? ResponseEntity.notFound().build()
                : ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(image);
    }

    private String showProfile(User user, EmployeeCard card, Model model) {
        card.addBlankLines();
        model.addAttribute("card", card);
        model.addAttribute("employmentTypes", EmployeeCard.EMPLOYMENT_TYPES);
        model.addAttribute("hasPhoto", cardService.hasPhoto(user.getId()));
        model.addAttribute("hasSignature", signatureService.findStoredName(user.getId()) != null);
        return "profile";
    }
}
