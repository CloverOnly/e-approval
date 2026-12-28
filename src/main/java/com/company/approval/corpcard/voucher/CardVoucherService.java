package com.company.approval.corpcard.voucher;

import com.company.approval.audit.AccountingAuditService;
import com.company.approval.closing.PeriodGuard;
import com.company.approval.common.BusinessException;
import com.company.approval.corpcard.AccountingAccess;
import com.company.approval.corpcard.AccountingSetting;
import com.company.approval.corpcard.AccountingSettingService;
import com.company.approval.corpcard.CardTransaction;
import com.company.approval.corpcard.TransactionMapper;
import com.company.approval.corpcard.VatStatus;
import com.company.approval.document.Document;
import com.company.approval.document.DocumentMapper;
import com.company.approval.document.DocumentService;
import com.company.approval.document.DocumentStatus;
import com.company.approval.document.DocumentType;
import com.company.approval.evidence.Evidence;
import com.company.approval.evidence.EvidenceMapper;
import com.company.approval.user.User;
import com.company.approval.voucher.TransferForm;
import com.company.approval.voucher.TransferRow;
import com.company.approval.voucher.VoucherLine;
import com.company.approval.voucher.VoucherMapper;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 카드 내역으로 대체전표 초안을 만든다. 만든 전표는 기존 전자결재로 올리고 승인받는다.
 * 여기서는 초안까지만 만들고 자동으로 상신하지 않는다.
 */
@Service
public class CardVoucherService {

    private static final int MAX_TRANSACTIONS = 300;

    /** 문서 화면에 보여줄 카드 내역과 증빙. */
    public record CardVoucher(boolean reversal, Long relatedDocumentId, List<CardTransaction> transactions,
                              Map<Long, List<Evidence>> evidences) {

        public long getTotal() { return transactions.stream().mapToLong(CardTransaction::getAmount).sum(); }
    }

    private final CardVoucherMapper mapper;
    private final TransactionMapper transactionMapper;
    private final EvidenceMapper evidenceMapper;
    private final VoucherMapper voucherMapper;
    private final DocumentMapper documentMapper;
    private final DocumentService documentService;
    private final AccountingSettingService settingService;
    private final PeriodGuard periodGuard;
    private final AccountingAccess access;
    private final AccountingAuditService auditService;

    public CardVoucherService(CardVoucherMapper mapper, TransactionMapper transactionMapper, EvidenceMapper evidenceMapper,
                              VoucherMapper voucherMapper, DocumentMapper documentMapper, DocumentService documentService,
                              AccountingSettingService settingService, PeriodGuard periodGuard, AccountingAccess access,
                              AccountingAuditService auditService) {
        this.mapper = mapper;
        this.transactionMapper = transactionMapper;
        this.evidenceMapper = evidenceMapper;
        this.voucherMapper = voucherMapper;
        this.documentMapper = documentMapper;
        this.documentService = documentService;
        this.settingService = settingService;
        this.periodGuard = periodGuard;
        this.access = access;
        this.auditService = auditService;
    }

    public List<CardVoucherMapper.Row> search(YearMonth month) {
        return mapper.search(month.atDay(1));
    }

    // ---------- 만들기 ----------

    /** 고른 내역으로 초안을 만든다. 하나라도 만들 수 없으면 이유를 모아 알리고 아무것도 만들지 않는다. */
    @Transactional
    public List<Long> create(String loginId, List<Long> ids, VoucherGrouping grouping) {
        User user = access.accountant(loginId);
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("먼저 내역을 골라주세요.");
        }
        List<Long> chosen = ids.stream().distinct().sorted().toList();
        if (chosen.size() > MAX_TRANSACTIONS) {
            throw new BusinessException("한 번에 " + MAX_TRANSACTIONS + "건까지 만들 수 있습니다.");
        }
        transactionMapper.lock(chosen);   // 동시에 눌러도 뒤의 요청은 기다렸다가 이미 만든 전표를 본다
        List<CardTransaction> transactions = transactionMapper.findByIds(chosen);
        if (transactions.size() != chosen.size()) {
            throw new BusinessException("없는 내역이 섞여 있습니다. 목록을 새로 열어주세요.");
        }
        checkReady(transactions);
        periodGuard.requireOpen(transactions.stream().map(CardTransaction::getUsedOn).toList());
        String payable = settingService.required(AccountingSetting.PAYABLE_ACCOUNT);
        String vat = transactions.stream().anyMatch(t -> VoucherDraft.vat(t) != 0)
                ? settingService.required(AccountingSetting.VAT_ACCOUNT) : null;

        Map<String, List<CardTransaction>> groups = new LinkedHashMap<>();
        transactions.forEach(t -> groups.computeIfAbsent(YearMonth.from(t.getUsedOn()) + "|" + key(t, grouping), k -> new ArrayList<>()).add(t));
        List<Long> documents = new ArrayList<>();
        for (List<CardTransaction> group : groups.values()) {
            Long documentId = documentService.saveDraft(loginId, DocumentType.TRANSFER, null, VoucherDraft.of(group, payable, vat), List.of());
            for (CardTransaction t : group) {
                link(t.getId(), documentId, payable);
                auditService.record("TRANSACTION", t.getId(), user.getId(), "전표 초안 만들기", null, Map.of("전표", documentId), null);
            }
            documents.add(documentId);
        }
        return documents;
    }

    private Object key(CardTransaction t, VoucherGrouping grouping) {
        return switch (grouping) {
            case ONE -> "";
            case EACH -> t.getId();
            case BY_USER -> t.getUserId();
            case BY_CARD -> t.getCardId();
        };
    }

    private void checkReady(List<CardTransaction> transactions) {
        List<String> problems = new ArrayList<>();
        for (CardTransaction t : transactions) {
            String problem = problem(t);
            if (problem != null) {
                problems.add(VoucherDraft.description(t) + ": " + problem);
            }
        }
        if (!problems.isEmpty()) {
            String more = problems.size() > 5 ? " 외 " + (problems.size() - 5) + "건" : "";
            throw new BusinessException("전표를 만들지 않았습니다. " + String.join(" / ", problems.subList(0, Math.min(5, problems.size()))) + more);
        }
    }

    private String problem(CardTransaction t) {
        if (t.getDocumentId() != null) {
            return "이미 전표가 있습니다";
        }
        if (t.isSettled()) {
            return "전부 취소되어 전표가 필요 없습니다";
        }
        if (t.getUserId() == null) {
            return "사용자를 정해주세요";
        }
        if (t.getAccountName() == null) {
            return "계정과목을 정해주세요";
        }
        if (t.getVatStatus() == VatStatus.UNKNOWN) {
            return "부가세 공제 여부를 정해주세요";
        }
        if (t.getVatStatus() == VatStatus.DEDUCTIBLE && t.getVatAmount() == null) {
            return "공제할 부가세 금액이 없습니다. 내역을 열어 입력해주세요";
        }
        return null;
    }

    private void link(Long transactionId, Long documentId, String payable) {
        try {
            mapper.insertLink(transactionId, documentId, payable);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("그사이 전표를 만든 내역이 있습니다. 목록을 새로 열어주세요.");
        }
    }

    // ---------- 풀기, 취소 ----------

    /** 올리기 전의 초안을 버린다. 초안 문서는 남지만 다시 올릴 수 없다. */
    @Transactional
    public void release(String loginId, Long documentId, String reason) {
        User user = access.accountant(loginId);
        checkReason(reason, "버리는 이유");
        List<Long> ids = mapper.findTransactionIds(documentId);
        CardVoucherMapper.Payment payment = mapper.findPayment(documentId);
        CardVoucherMapper.Reversal reversal = mapper.findReversal(documentId);
        if (ids.isEmpty() && payment == null && reversal == null) {
            throw new BusinessException("카드 내역으로 만든 전표가 아닙니다.");
        }
        if (!ids.isEmpty()) {
            transactionMapper.lock(ids);
        }
        Document document = documentMapper.findByIdForUpdate(documentId);
        if (!document.isEditable()) {
            throw new BusinessException(document.getStatus().getLabel() + " 상태인 전표는 버릴 수 없습니다."
                    + (document.isApproved() ? " 취소 전표를 만들어주세요." : ""));
        }
        if (ids.isEmpty()) {
            mapper.discardPayment(documentId);
            mapper.discardReversal(documentId);
            auditService.record("VOUCHER", documentId, user.getId(), "초안 버리기", null, null, reason);
            return;
        }
        periodGuard.requireOpen(transactionMapper.findByIds(ids).stream().map(CardTransaction::getUsedOn).toList());
        mapper.release(documentId, reason);
        ids.forEach(id -> auditService.record("TRANSACTION", id, user.getId(), "전표 연결 풀기", Map.of("전표", documentId), null, reason));
    }

    /** 승인된 전표는 지우지 않고, 차변과 대변을 뒤집은 취소 전표의 초안을 만든다. 승인되어야 연결이 풀린다. */
    @Transactional
    public Long reverse(String loginId, Long documentId, String reason) {
        User user = access.accountant(loginId);
        checkReason(reason, "취소하는 이유");
        Document original = documentMapper.findByIdForUpdate(documentId);
        CardVoucherMapper.Payment payment = mapper.findPayment(documentId);
        if (original == null || (payment == null || payment.discarded()) && mapper.findLinks(documentId).active() == 0) {
            throw new BusinessException("카드 내역으로 만든 전표가 아닙니다.");
        }
        if (original.getStatus() != DocumentStatus.APPROVED) {
            throw new BusinessException("승인된 전표만 취소 전표를 만들 수 있습니다.");
        }
        if (mapper.findReversalOf(documentId) != null) {
            throw new BusinessException("이미 취소 전표를 만들었습니다.");
        }
        periodGuard.requireOpen(payment != null ? List.of(payment.paidOn())
                : transactionMapper.findByIds(mapper.findTransactionIds(documentId)).stream().map(CardTransaction::getUsedOn).toList());
        TransferForm form = new TransferForm();
        form.setRows(voucherMapper.findTransferRows(documentId));
        Long reversalId = documentService.saveDraft(loginId, DocumentType.TRANSFER, null, VoucherDraft.reverse(form), List.of());
        mapper.insertReversal(reversalId, documentId, reason);
        mapper.findTransactionIds(documentId).forEach(id -> auditService.record("TRANSACTION", id, user.getId(), "취소 전표 만들기",
                Map.of("전표", documentId), Map.of("취소 전표", reversalId), reason));
        return reversalId;
    }

    // ---------- 카드대금 ----------

    /** 통장에서 카드대금이 나갔을 때. 비용이 아니라 카드 채무를 없앤다. */
    @Transactional
    public Long createPayment(String loginId, String issuer, LocalDate paidOn, long amount) {
        User user = access.accountant(loginId);
        if (issuer == null || issuer.length() > 30) {
            throw new BusinessException("카드사를 30자 안으로 입력해주세요.");
        }
        if (amount <= 0 || amount > 99_999_999_999L) {
            throw new BusinessException("나간 금액을 확인해주세요.");
        }
        periodGuard.requireOpen(paidOn);
        String payable = settingService.required(AccountingSetting.PAYABLE_ACCOUNT);
        TransferRow row = new TransferRow();
        row.setDebit(line(payable, issuer + " 카드대금", amount));
        row.setCredit(line(settingService.required(AccountingSetting.BANK_ACCOUNT), issuer + " 카드대금 출금", amount));
        TransferForm form = new TransferForm();
        form.getRows().add(row);
        form.setWrittenOn(paidOn);
        Long documentId = documentService.saveDraft(loginId, DocumentType.TRANSFER, null, form, List.of());
        mapper.insertPayment(new CardVoucherMapper.Payment(documentId, issuer, paidOn, amount, payable, false), user.getId());
        auditService.record("VOUCHER", documentId, user.getId(), "카드대금 전표 만들기", null, Map.of("카드사", issuer, "출금일", paidOn.toString(), "금액", amount), null);
        return documentId;
    }

    private VoucherLine line(String account, String description, long amount) {
        VoucherLine line = new VoucherLine();
        line.setAccountName(account);
        line.setDescription(description);
        line.setAmount(amount);
        return line;
    }

    private void checkReason(String reason, String name) {
        if (reason == null || reason.isBlank() || reason.length() > 400) {
            throw new BusinessException(name + "를 400자 안으로 적어주세요.");
        }
    }

    // ---------- 문서 화면 ----------

    /** 이 문서에 연결된 카드 내역. 카드 전표가 아니면 null이다. 볼 권한은 부르는 쪽에서 문서로 확인한다. */
    public CardVoucher find(Long documentId) {
        CardVoucherMapper.Reversal reversal = mapper.findReversal(documentId);
        List<Long> ids = mapper.findTransactionIds(reversal == null ? documentId : reversal.originalDocumentId());
        Long related = reversal == null ? mapper.findReversalOf(documentId) : reversal.originalDocumentId();
        if (ids.isEmpty() && related == null) {
            return null;
        }
        List<CardTransaction> transactions = ids.isEmpty() ? List.of() : transactionMapper.findByIds(ids);
        Map<Long, List<Evidence>> evidences = new LinkedHashMap<>();
        transactions.forEach(t -> evidences.put(t.getId(), evidenceMapper.findByTransaction(t.getId())));
        return new CardVoucher(reversal != null, related, transactions, evidences);
    }
}