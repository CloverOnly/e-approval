package com.company.approval.approval;

import com.company.approval.audit.AuditService;
import com.company.approval.common.BusinessException;
import com.company.approval.common.Hashes;
import com.company.approval.document.Document;
import com.company.approval.document.DocumentMapper;
import com.company.approval.document.DocumentService;
import com.company.approval.document.DocumentStatus;
import com.company.approval.document.DocumentView;
import com.company.approval.file.FileStorage;
import com.company.approval.paper.PdfService;
import com.company.approval.signature.SignatureService;
import com.company.approval.user.User;
import com.company.approval.user.UserService;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApprovalService {

    private final DocumentMapper documentMapper;
    private final DocumentService documentService;
    private final ApprovalMapper approvalMapper;
    private final SignatureService signatureService;
    private final PdfService pdfService;
    private final FileStorage fileStorage;
    private final UserService userService;
    private final AuditService auditService;

    public ApprovalService(DocumentMapper documentMapper, DocumentService documentService,
                           ApprovalMapper approvalMapper, SignatureService signatureService,
                           PdfService pdfService, FileStorage fileStorage,
                           UserService userService, AuditService auditService) {
        this.documentMapper = documentMapper;
        this.documentService = documentService;
        this.approvalMapper = approvalMapper;
        this.signatureService = signatureService;
        this.pdfService = pdfService;
        this.fileStorage = fileStorage;
        this.userService = userService;
        this.auditService = auditService;
    }

    /**
     * 승인하고 서명이 들어간 PDF를 저장한다.
     * PDF를 만들지 못하면 승인도 취소된다. 승인됐는데 PDF가 없는 문서를 만들지 않기 위해서다.
     */
    @Transactional
    public void approve(String loginId, Long id, int version, String newSignature) {
        User ceo = requireCeo(loginId);
        Document document = lockPending(ceo, id, version);
        String signature = signatureService.signatureForSigning(ceo.getId(), newSignature);

        Approval approval = decision(ceo, document, "APPROVED");
        approval.setSignature(signature);
        createPdf(document, approval);
        finish(ceo, document, approval, DocumentStatus.PENDING, DocumentStatus.APPROVED, "승인");
    }

    @Transactional
    public void reject(String loginId, Long id, int version, String reason) {
        User ceo = requireCeo(loginId);
        recordRejection(ceo, lockPending(ceo, id, version), reason, "반려");
    }

    /**
     * 사장님 승인이 없는 결재라인에서 마지막 접수로 결재를 끝낸다. 승인과 똑같이 PDF를 저장한다.
     * 누가 접수할 수 있는지와 문서 잠금은 ReceiptService에서 먼저 확인한다.
     */
    @Transactional
    public void completeByReceiver(User receiver, Document document, String signature) {
        Approval approval = decision(receiver, document, "APPROVED");
        approval.setSignature(signature);
        createPdf(document, approval);
        finish(receiver, document, approval, DocumentStatus.RECEIVING, DocumentStatus.APPROVED, "접수로 결재 완료");
    }

    /** 반려를 기록한다. 접수자도 쓴다. 누가 반려할 수 있는지와 문서 잠금은 부르는 쪽에서 먼저 확인한다. */
    @Transactional
    public void recordRejection(User user, Document document, String reason, String action) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("반려 사유를 입력해주세요.");
        }
        if (reason.length() > 500) {
            throw new BusinessException("반려 사유는 500자까지 쓸 수 있습니다.");
        }
        Approval approval = decision(user, document, "REJECTED");
        approval.setReason(reason.strip());
        finish(user, document, approval, document.getStatus(), DocumentStatus.REJECTED, action);
    }

    /** 주소 권한(SecurityConfig)과 별개로 여기서도 확인한다. ADMIN도 대신 승인할 수 없다. */
    private User requireCeo(String loginId) {
        User user = userService.getByLoginId(loginId);
        if (!user.isCeo()) {
            throw new AccessDeniedException("사장님만 결재할 수 있습니다.");
        }
        return user;
    }

    /** 문서를 잠근 뒤에 확인한다. 버튼을 두 번 눌러도 두 번째 요청은 여기서 막힌다. */
    private Document lockPending(User ceo, Long id, int version) {
        Document document = documentMapper.findByIdForUpdate(id);
        if (document == null || !document.isPending()) {
            throw new BusinessException("이미 처리했거나 신청자가 취소한 문서입니다.");
        }
        if (!document.isWaitingFor(ceo.getId())) {
            throw new BusinessException("결재라인에서 다른 사장님이 승인하도록 정한 문서입니다.");
        }
        if (document.getVersion() != version) {
            throw new BusinessException("보는 동안 문서 내용이 바뀌었습니다. 다시 열어 확인해주세요.");
        }
        return document;
    }

    private Approval decision(User user, Document document, String result) {
        Approval approval = new Approval();
        approval.setDocumentId(document.getId());
        approval.setApproverId(user.getId());
        approval.setApproverName(user.getName());
        approval.setResult(result);
        approval.setIp(auditService.clientIp());
        approval.setDecidedAt(OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS));   // PDF와 DB의 시각을 같게 한다
        return approval;
    }

    private void createPdf(Document document, Approval approval) {
        document.setStatus(DocumentStatus.APPROVED);   // PDF에는 승인된 모습이 들어가야 한다
        DocumentView current = documentService.load(document);
        String html = pdfService.html(new DocumentView(document, current.form(), current.photos(), approval, current.receipts()));
        byte[] pdf = pdfService.render(html);
        approval.setContentSha256(Hashes.sha256(html.getBytes(StandardCharsets.UTF_8)));
        approval.setPdfSha256(Hashes.sha256(pdf));
        approval.setPdfFile(fileStorage.save(pdf, "pdf"));
    }

    private void finish(User user, Document document, Approval approval, DocumentStatus from, DocumentStatus to,
                        String action) {
        if (documentMapper.changeStatus(document.getId(), from, to) != 1) {
            throw new BusinessException("이미 처리한 문서입니다.");
        }
        approvalMapper.insert(approval);
        if (to == DocumentStatus.APPROVED) {
            documentService.afterApproved(document, user.getId());
        }
        auditService.record(document.getId(), user.getId(), action);
    }
}
