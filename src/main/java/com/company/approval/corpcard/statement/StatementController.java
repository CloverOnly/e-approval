package com.company.approval.corpcard.statement;

import com.company.approval.common.BusinessException;
import com.company.approval.corpcard.CorporateCardService;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/accounting/statements")
public class StatementController {

    private final StatementService statementService;
    private final CorporateCardService cardService;

    public StatementController(StatementService statementService, CorporateCardService cardService) {
        this.statementService = statementService;
        this.cardService = cardService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("statements", statementService.findAll());
        model.addAttribute("issuers", cardService.findAll().stream().map(card -> card.getIssuer()).distinct().toList());
        return "corpcard/statements";
    }

    @PostMapping
    public String upload(@RequestParam String issuer, @RequestParam(required = false) String declaredTotal,
                         @RequestParam MultipartFile file, Principal principal) {
        String name = issuer.isBlank() ? null : issuer.strip();
        return "redirect:/accounting/statements/" + statementService.upload(principal.getName(), name, won(declaredTotal), file);
    }

    @GetMapping("/{id:\\d+}")
    public String preview(@PathVariable Long id, Model model) {
        StatementService.Preview preview = statementService.preview(id);
        model.addAttribute("preview", preview);
        model.addAttribute("statement", preview.statement());
        model.addAttribute("fields", StatementField.values());
        model.addAttribute("cards", cardService.findAll());
        return "corpcard/statement";
    }

    @PostMapping("/{id:\\d+}/mapping")
    public String saveMapping(@PathVariable Long id, @RequestParam(defaultValue = "0") int headerRow,
                              @RequestParam(required = false) Long cardId, @RequestParam(required = false) String declaredTotal,
                              @RequestParam Map<String, String> input, Principal principal, RedirectAttributes redirect) {
        Map<StatementField, Integer> columns = new EnumMap<>(StatementField.class);
        for (StatementField field : StatementField.values()) {
            String column = input.getOrDefault("column_" + field.name(), "");
            if (column.matches("[0-9]{1,2}")) {
                columns.put(field, Integer.valueOf(column));
            }
        }
        return back(id, redirect, () -> {
            statementService.saveMapping(principal.getName(), id, new StatementMapping(headerRow, columns, cardId), won(declaredTotal));
            return "열 설정을 바꿨습니다. 아래 미리보기를 확인해주세요.";
        });
    }

    @PostMapping("/{id:\\d+}/register")
    public String register(@PathVariable Long id, @RequestParam(required = false) String skipReason, Principal principal,
                           RedirectAttributes redirect) {
        return back(id, redirect, () -> statementService.register(principal.getName(), id, skipReason) + "건을 등록했습니다.");
    }

    @PostMapping("/{id:\\d+}/total")
    public String total(@PathVariable Long id, @RequestParam(required = false) String declaredTotal, Principal principal,
                        RedirectAttributes redirect) {
        return back(id, redirect, () -> {
            statementService.changeDeclaredTotal(principal.getName(), id, won(declaredTotal));
            return "명세서 합계를 저장했습니다.";
        });
    }

    @PostMapping("/{id:\\d+}/discard")
    public String discard(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        statementService.discard(principal.getName(), id);
        redirect.addFlashAttribute("message", "올린 명세서를 취소했습니다.");
        return "redirect:/accounting/statements";
    }

    @PostMapping("/{id:\\d+}/undo")
    public String undo(@PathVariable Long id, @RequestParam(required = false) String reason, Principal principal,
                       RedirectAttributes redirect) {
        return back(id, redirect, () -> {
            statementService.undo(principal.getName(), id, reason);
            return "등록을 되돌렸습니다.";
        });
    }

    @GetMapping("/{id:\\d+}/file")
    public ResponseEntity<byte[]> file(@PathVariable Long id) {
        CardStatement statement = statementService.getById(id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(statement.getOriginalName(), StandardCharsets.UTF_8).build().toString())
                .body(statementService.original(statement));
    }

    private String back(Long id, RedirectAttributes redirect, Supplier<String> work) {
        try {
            redirect.addFlashAttribute("message", work.get());
        } catch (BusinessException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/accounting/statements/" + id;
    }

    /** 쉼표를 넣어 쓴 합계. 비워 두면 null이다. */
    private Long won(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String digits = text.replaceAll("[,\\s원]", "");
        if (!digits.matches("-?[0-9]{1,12}")) {
            throw new BusinessException("명세서 합계를 숫자로 입력해주세요.");
        }
        return Long.valueOf(digits);
    }
}