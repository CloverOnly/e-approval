package com.company.approval.receipt;

import com.company.approval.approval.ApprovalService;
import com.company.approval.audit.AuditService;
import com.company.approval.common.BusinessException;
import com.company.approval.document.Document;
import com.company.approval.document.DocumentMapper;
import com.company.approval.document.DocumentStatus;
import com.company.approval.signature.SignatureService;
import com.company.approval.user.User;
import com.company.approval.user.UserService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 접수 권한이 있는 사람이 서명하고 접수한다. 접수하면 사장님에게 넘어가고, 사장님 승인이 없는 문서는 여기서 끝난다. */
@Service
public class ReceiptService {

    private final ReceiptMapper receiptMapper;
    private final DocumentMapper documentMapper;
    private final ApprovalService approvalService;
    private final SignatureService signatureService;
    private final UserService userService;
    private final AuditService auditService;

    public ReceiptService(ReceiptMapper receiptMapper, DocumentMapper documentMapper, ApprovalService approvalService,
                          SignatureService signatureService, UserService userService, AuditService auditService) {
        this.receiptMapper = receiptMapper;
        this.documentMapper = documentMapper;
        this.approvalService = approvalService;
        this.signatureService = signatureService;
        this.userService = userService;
        this.auditService = auditService;
    }

    @Transactional
    public void receive(String loginId, Long id, int version, String newSignature) {
        User receiver = requireReceiver(loginId);
        Document document = lockWaiting(id, version);

        String signature = signatureService.signatureForSigning(receiver.getId(), newSignature);
        receiptMapper.insert(id, receiver, signature, auditService.clientIp());
        auditService.record(id, receiver.getId(), "접수");
        boolean own = document.getWriterId().equals(receiver.getId());
        if (own && !document.isNeedsApproval()) {
            // 혼자 신청하고 접수해서 결재까지 끝내지 못하게, 이때만 사장님에게 보낸다
            documentMapper.requireApproval(id);
        }
        if (own || document.isNeedsApproval()) {
            documentMapper.changeStatus(id, DocumentStatus.RECEIVING, DocumentStatus.PENDING);
        } else {
            approvalService.completeByReceiver(receiver, document, signature);
        }
    }

    @Transactional
    public void reject(String loginId, Long id, int version, String reason) {
        User receiver = requireReceiver(loginId);
        Document document = lockWaiting(id, version);
        receiptMapper.insert(id, receiver, null, auditService.clientIp());
        approvalService.recordRejection(receiver, document, reason, "접수 반려");
    }

    public int countWaiting() {
        return receiptMapper.countWaiting();
    }

    /** DB의 권한을 그때그때 확인한다. 권한을 주거나 빼면 다시 로그인하지 않아도 바로 적용된다. */
    public User requireReceiver(String loginId) {
        User user = userService.getByLoginId(loginId);
        if (!user.isReceiver()) {
            throw new AccessDeniedException("접수 권한이 있는 사람만 접수할 수 있습니다.");
        }
        return user;
    }

    /** 문서를 잠근 뒤에 확인한다. 버튼을 두 번 눌러도 두 번째 요청은 여기서 막힌다. */
    private Document lockWaiting(Long id, int version) {
        Document document = documentMapper.findByIdForUpdate(id);
        if (document == null || !document.isReceiving()) {
            throw new BusinessException("이미 처리했거나 신청자가 취소한 문서입니다.");
        }
        if (document.getVersion() != version) {
            throw new BusinessException("보는 동안 문서 내용이 바뀌었습니다. 다시 열어 확인해주세요.");
        }
        return document;
    }
}
