package com.company.approval.closing;

import com.company.approval.common.BusinessException;
import com.company.approval.corpcard.TransactionService;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Principal;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.servlet.http.HttpServletResponse;

/** 월별 마감과 세무사무실 제출자료. */
@Controller
@RequestMapping("/accounting")
public class PeriodController {

    private static final String MONTH = "yyyy-MM";

    private final PeriodService periodService;
    private final TaxExportService exportService;
    private final TransactionService transactionService;

    public PeriodController(PeriodService periodService, TaxExportService exportService, TransactionService transactionService) {
        this.periodService = periodService;
        this.exportService = exportService;
        this.transactionService = transactionService;
    }

    @GetMapping("/periods")
    public String periods(@RequestParam(required = false) @DateTimeFormat(pattern = MONTH) YearMonth month, Model model) {
        YearMonth shown = month == null ? transactionService.latestMonth() : month;
        model.addAttribute("month", shown);
        model.addAttribute("months", periodService.months());
        model.addAttribute("closed", periodService.isClosed(shown));
        model.addAttribute("checks", periodService.checks(shown));
        model.addAttribute("events", periodService.events(shown));
        return "closing/periods";
    }

    @PostMapping("/periods/close")
    public String close(@RequestParam @DateTimeFormat(pattern = MONTH) YearMonth month, @RequestParam(required = false) String reason,
                        Principal principal, RedirectAttributes redirect) {
        return back(month, redirect, "마감했습니다. 이 달의 카드 내역과 전표는 고칠 수 없습니다.",
                () -> periodService.close(principal.getName(), month, blankToNull(reason)));
    }

    @PostMapping("/periods/reopen")
    public String reopen(@RequestParam @DateTimeFormat(pattern = MONTH) YearMonth month, @RequestParam(required = false) String reason,
                         Principal principal, RedirectAttributes redirect) {
        return back(month, redirect, "마감을 해제했습니다.", () -> periodService.reopen(principal.getName(), month, blankToNull(reason)));
    }

    @GetMapping("/exports")
    public String exports(@RequestParam(required = false) @DateTimeFormat(pattern = MONTH) YearMonth month, Model model) {
        YearMonth shown = month == null ? transactionService.latestMonth() : month;
        model.addAttribute("month", shown);
        model.addAttribute("closed", periodService.isClosed(shown));
        model.addAttribute("vouchers", exportService.approvedVouchers(shown));
        model.addAttribute("history", exportService.history(shown));
        return "closing/exports";
    }

    /** 만든 기록을 남기므로 POST로 받는다. */
    @PostMapping("/exports/zip")
    public void zip(@RequestParam @DateTimeFormat(pattern = MONTH) YearMonth month, Principal principal,
                    HttpServletResponse response) throws IOException {
        Path file = exportService.zip(principal.getName(), month);
        try {
            response.setContentType("application/zip");
            response.setContentLengthLong(Files.size(file));
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION, disposition(ContentDisposition.attachment(), month, "제출자료.zip"));
            try (OutputStream out = response.getOutputStream()) {
                Files.copy(file, out);
            }
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @GetMapping("/exports/vouchers.pdf")
    public ResponseEntity<byte[]> combined(@RequestParam @DateTimeFormat(pattern = MONTH) YearMonth month, Principal principal) {
        byte[] pdf = exportService.combinedPdf(principal.getName(), month);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition(ContentDisposition.inline(), month, "전표와증빙.pdf")).body(pdf);
    }

    @GetMapping("/exports/workbook.xlsx")
    public ResponseEntity<byte[]> workbook(@RequestParam @DateTimeFormat(pattern = MONTH) YearMonth month, Principal principal) {
        byte[] excel = exportService.workbook(principal.getName(), month);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition(ContentDisposition.attachment(), month, "회계자료.xlsx")).body(excel);
    }

    private String disposition(ContentDisposition.Builder builder, YearMonth month, String name) {
        return builder.filename(exportService.fileName(month, name), StandardCharsets.UTF_8).build().toString();
    }

    private String back(YearMonth month, RedirectAttributes redirect, String done, Runnable work) {
        try {
            work.run();
            redirect.addFlashAttribute("message", done);
        } catch (BusinessException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/accounting/periods?month=" + month;
    }

    private String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}