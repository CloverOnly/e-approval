package com.company.approval.evidence;

import com.company.approval.audit.AccountingAuditService;
import com.company.approval.corpcard.CardTransaction;
import com.company.approval.corpcard.EvidenceStatus;
import com.company.approval.corpcard.TransactionKind;
import com.company.approval.corpcard.TransactionMapper;
import com.company.approval.user.User;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 먼저 올린 영수증과 카드 내역을 잇는다.
 * 승인번호와 금액이 모두 같고 짝이 하나뿐일 때만 자동으로 잇고, 나머지는 회계 담당자가 후보를 보고 정한다.
 */
@Component
public class EvidenceMatcher {

    private final EvidenceMapper evidenceMapper;
    private final TransactionMapper transactionMapper;
    private final AccountingAuditService auditService;

    public EvidenceMatcher(EvidenceMapper evidenceMapper, TransactionMapper transactionMapper,
                           AccountingAuditService auditService) {
        this.evidenceMapper = evidenceMapper;
        this.transactionMapper = transactionMapper;
        this.auditService = auditService;
    }

    /** 새로 등록한 내역에 맞는 영수증을 찾는다. */
    public void matchTransaction(User user, Long transactionId) {
        CardTransaction transaction = transactionMapper.findById(transactionId);
        if (transaction.getApprovalNo() == null || transaction.getKind() != TransactionKind.APPROVAL) {
            return;
        }
        List<Evidence> found = evidenceMapper.findExact(transaction.getApprovalNo(), transaction.getAmount(), transaction.getUserId());
        if (found.size() == 1) {
            List<Long> rivals = evidenceMapper.findExactTransactions(transaction.getApprovalNo(), transaction.getAmount(),
                    found.getFirst().getOwnerId());
            if (rivals.equals(List.of(transactionId))) {
                connect(user, found.getFirst(), transaction, "AUTO");
            }
        }
    }

    /** 새로 올린 영수증에 맞는 거래의 번호. 하나로 정해지지 않으면 null이다. */
    Long findTransaction(Evidence evidence) {
        if (evidence.getApprovalNo() == null) {
            return null;
        }
        List<Long> found = evidenceMapper.findExactTransactions(evidence.getApprovalNo(), evidence.getAmount(), evidence.getOwnerId());
        boolean onlyOne = found.size() == 1
                && evidenceMapper.findExact(evidence.getApprovalNo(), evidence.getAmount(), evidence.getOwnerId()).size() == 1;
        return onlyOne ? found.getFirst() : null;
    }

    /** 영수증을 잇고 거래의 상태를 바꾼다. 거래를 고칠 수 있는지는 부르는 쪽에서 먼저 확인한다. */
    void connect(User user, Evidence evidence, CardTransaction transaction, String matchType) {
        if (evidenceMapper.link(evidence.getId(), transaction.getId(), matchType) != 1) {
            return;
        }
        submitted(transaction, evidence);
        auditService.record("TRANSACTION", transaction.getId(), user.getId(),
                matchType.equals("AUTO") ? "영수증 자동 연결" : "영수증 연결", null,
                Map.of("영수증", evidence.getId(), "파일", evidence.getOriginalName()), null);
    }

    /** 영수증이 들어온 거래의 상태. 영수증 금액이 카드 금액과 다르면 사람이 보도록 "검토 필요"로 둔다. */
    void submitted(CardTransaction transaction, Evidence evidence) {
        boolean different = evidence.getAmount() != null && evidence.getAmount() != transaction.getAmount();
        transaction.setEvidenceStatus(different ? EvidenceStatus.NEEDS_REVIEW : EvidenceStatus.SUBMITTED);
        if (transaction.getPurpose() == null) {
            transaction.setPurpose(evidence.getPurpose());
        }
        if (transaction.getUserId() == null && !"DIRECT".equals(evidence.getMatchType())) {
            transaction.setUserId(evidence.getOwnerId());   // 공용카드는 영수증을 미리 올린 사람이 쓴 사람이다
        }
        transactionMapper.update(transaction);
        evidenceMapper.resolveRequest(transaction.getId());
    }
}