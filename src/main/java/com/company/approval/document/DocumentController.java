package com.company.approval.document;

import com.company.approval.attachment.Attachment;
import com.company.approval.attachment.AttachmentService;
import com.company.approval.audit.AuditService;
import com.company.approval.corpcard.voucher.CardVoucherService;
import com.company.approval.corpcard.voucher.VoucherBundleService;
import com.company.approval.evidence.Evidence;
import com.company.approval.evidence.EvidenceFiles;
import com.company.approval.evidence.EvidenceService;
import com.company.approval.menu.MenuService;
import com.company.approval.paper.PaperService;
import com.company.approval.paper.PdfService;
import com.company.approval.signature.SignatureService;
import com.company.approval.user.User;
import com.company.approval.user.UserService;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 문서함과 상세 화면. */
@Controller
@RequestMapping("/documents")
public class DocumentController {

    private final DocumentService documentService;
    private final AttachmentService attachmentService;
    private final PaperService paperService;
    private final PdfService pdfService;
    private final SignatureService signatureService;
    private final UserService userService;
    private final AuditService auditService;
    private final CardVoucherService cardVoucherService;
    private final VoucherBundleService bundleService;
    private final EvidenceService evidenceService;
    private final MenuService menuService;

    public DocumentController(DocumentService documentService, AttachmentService attachmentService,
                              PaperService paperService, PdfService pdfService, SignatureService signatureService,
                              UserService userService, AuditService auditService, CardVoucherService cardVoucherService,
                              VoucherBundleService bundleService, EvidenceService evidenceService, MenuService menuService) {
        this.documentService = documentService;
        this.attachmentService = attachmentService;
        this.paperService = paperService;
        this.pdfService = pdfService;
        this.signatureService = signatureService;
        this.userService = userService;
        this.auditService = auditService;
        this.cardVoucherService = cardVoucherService;
        this.bundleService = bundleService;
        this.evidenceService = evidenceService;
        this.menuService = menuService;
    }

    /** 기존 문서 선택 주소는 첫 번째 신청서 목록으로 보낸다. 모두 숨겼으면 문서함으로 보낸다. */
    @GetMapping("/new")
    public String chooseType() {
        return menuService.visibleTypes().stream().findFirst()
                .map(type -> "redirect:/documents/" + type.getPath()).orElse("redirect:/documents");
    }

    @GetMapping
    public String list(@ModelAttribute("search") DocumentSearch search, BindingResult ignored,
                       @ModelAttribute(name = "me", binding = false) User me, Model model) {
        return archive(search, me, me.isCeo(), "/documents", model);
    }

    @GetMapping("/mine")
    public String mine(@ModelAttribute("search") DocumentSearch search, BindingResult ignored,
                       @ModelAttribute(name = "me", binding = false) User me, Model model) {
        return archive(search, me, false, "/documents/mine", model);
    }

    private String archive(DocumentSearch search, User me, boolean allDocuments, String path, Model model) {
        DocumentService.Archive archive = documentService.archive(me, search, allDocuments);
        model.addAttribute("archivePath", path);
        model.addAttribute("allDocuments", allDocuments);
        model.addAttribute("result", archive.page());
        model.addAttribute("statusCounts", archive.statusCounts());
        model.addAttribute("totalCount", archive.total());
        model.addAttribute("types", menuService.visibleTypes());
        model.addAttribute("statuses", List.of(DocumentStatus.PENDING, DocumentStatus.APPROVED,
                DocumentStatus.DRAFT, DocumentStatus.RECEIVING, DocumentStatus.REJECTED));
        return "document/list";
    }

    @GetMapping("/{id:\\d+}")
    public String detail(@PathVariable Long id, Principal principal, Model model) {
        DocumentView view = documentService.view(principal.getName(), id);
        User me = userService.getByLoginId(principal.getName());
        Document document = view.document();
        boolean canDecide = me.isCeo() && document.isWaitingFor(me.getId());
        boolean canReceive = view.canReceive(me);
        model.addAttribute("document", document);
        model.addAttribute("decision", view.decision());
        model.addAttribute("paper", paperService.forScreen(view));
        model.addAttribute("history", auditService.history(id));
        model.addAttribute("cardVoucher", cardVoucherService.find(id));
        model.addAttribute("mine", document.getWriterId().equals(me.getId()));
        model.addAttribute("canDecide", canDecide);
        model.addAttribute("canReceive", canReceive);
        model.addAttribute("hasSignature", (canDecide || canReceive) && signatureService.findStoredName(me.getId()) != null);
        return "document/detail";
    }

    @PostMapping("/{id:\\d+}/recall")
    public String recall(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        Document document = documentService.recall(principal.getName(), id);
        redirect.addFlashAttribute("message", "신청을 취소했습니다. 고친 뒤 다시 올려주세요.");
        return "redirect:/documents/" + document.getDocType().getPath() + "/" + id + "/edit";
    }

    @PostMapping("/{id:\\d+}/copy")
    public String copy(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        Document copy = documentService.copy(principal.getName(), id);
        redirect.addFlashAttribute("message", "내용을 복사해 새 문서를 만들었습니다.");
        return "redirect:/documents/" + copy.getDocType().getPath() + "/" + copy.getId() + "/edit";
    }

    @GetMapping("/{id:\\d+}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, Principal principal) {
        DocumentView view = documentService.view(principal.getName(), id);
        byte[] pdf = pdfService.pdfOf(view);
        auditService.record(id, userService.getByLoginId(principal.getName()).getId(), "PDF 받기");
        ContentDisposition file = ContentDisposition.attachment()
                .filename(pdfFileName(view.document()), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, file.toString())
                .body(pdf);
    }

    @GetMapping("/{id:\\d+}/photos/{photoId:\\d+}")
    public ResponseEntity<byte[]> photo(@PathVariable Long id, @PathVariable Long photoId, Principal principal) {
        // 문서를 볼 수 있는 사람만 사진도 볼 수 있다
        Attachment photo = documentService.view(principal.getName(), id).photos().stream()
                .filter(p -> p.getId().equals(photoId)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(attachmentService.read(photo));
    }

    /** 전표에 연결된 영수증. 전표를 볼 수 있는 사람(결재자, 접수자)만 본다. */
    @GetMapping("/{id:\\d+}/evidences/{evidenceId:\\d+}")
    public ResponseEntity<byte[]> evidence(@PathVariable Long id, @PathVariable Long evidenceId, Principal principal) {
        documentService.view(principal.getName(), id);
        CardVoucherService.CardVoucher voucher = cardVoucherService.find(id);
        Evidence evidence = voucher == null ? null : voucher.evidences().values().stream().flatMap(List::stream)
                .filter(e -> e.getId().equals(evidenceId)).findFirst().orElse(null);
        if (evidence == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return EvidenceFiles.inline(evidence, evidenceService.read(evidence));
    }

    /** 전표, 카드 사용내역, 영수증을 합친 PDF. 브라우저에서 바로 열어 인쇄할 수 있다. */
    @GetMapping("/{id:\\d+}/bundle")
    public ResponseEntity<byte[]> bundle(@PathVariable Long id, Principal principal) {
        DocumentView view = documentService.view(principal.getName(), id);
        byte[] pdf = bundleService.bundle(view);
        auditService.record(id, userService.getByLoginId(principal.getName()).getId(), "증빙 묶음 받기");
        ContentDisposition file = ContentDisposition.inline()
                .filename("증빙_" + pdfFileName(view.document()), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, file.toString()).body(pdf);
    }

    private String pdfFileName(Document document) {
        String number = document.getDocNo() == null ? document.getDocType().getPrefix() + "-작성중" : document.getDocNo();
        return number + "_" + document.getWriterName().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "") + ".pdf";
    }
}
