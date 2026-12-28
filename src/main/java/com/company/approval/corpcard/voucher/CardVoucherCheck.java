package com.company.approval.corpcard.voucher;

import com.company.approval.audit.AccountingAuditService;
import com.company.approval.closing.PeriodGuard;
import com.company.approval.common.BusinessException;
import com.company.approval.corpcard.CardTransaction;
import com.company.approval.corpcard.TransactionMapper;
import com.company.approval.document.DocumentStatus;
import com.company.approval.voucher.TransferForm;
import com.company.approval.voucher.VoucherLine;
import com.company.approval.voucher.VoucherMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * 카드 내역으로 만든 대체전표를 상신하고 승인할 때 확인한다. 초안은 작성 화면에서 고칠 수 있어 올릴 때 다시 비교한다.
 * 카드와 상관없는 대체전표에는 아무 일도 하지 않는다.
 */
@Component
public class CardVoucherCheck {

    private final CardVoucherMapper mapper;
    private final TransactionMapper transactionMapper;
    private final VoucherMapper voucherMapper;
    private final PeriodGuard periodGuard;
    private final AccountingAuditService auditService;

    public CardVoucherCheck(CardVoucherMapper mapper, TransactionMapper transactionMapper, VoucherMapper voucherMapper,
                            PeriodGuard periodGuard, AccountingAuditService auditService) {
        this.mapper = mapper;
        this.transactionMapper = transactionMapper;
        this.voucherMapper = voucherMapper;
        this.periodGuard = periodGuard;
        this.auditService = auditService;
    }

    public void beforeSubmit(Long documentId, TransferForm form) {
        CardVoucherMapper.Reversal reversal = mapper.findReversal(documentId);
        CardVoucherMapper.Payment payment = mapper.findPayment(documentId);
        CardVoucherMapper.Links links = mapper.findLinks(documentId);
        if (reversal != null && reversal.discarded() || payment != null && payment.discarded()) {
            throw new BusinessException("버린 초안이라 올릴 수 없습니다. 회계전표에서 새로 만들어주세요.");
        }
        if (reversal != null) {
            checkReversal(reversal, form);
        } else if (payment != null) {
            checkPayment(payment, form);
        } else if (links.total() > 0) {
            checkUse(documentId, links, form);
        }
    }

    private void checkUse(Long documentId, CardVoucherMapper.Links links, TransferForm form) {
        if (links.active() == 0) {
            throw new BusinessException("카드 내역과 연결을 푼 전표라 올릴 수 없습니다. 카드 이용내역에서 새로 만들어주세요.");
        }
        periodGuard.requireOpen(usedDays(documentId));
        long payable = -net(form).getOrDefault(links.payableAccount(), 0L);
        if (payable != links.amount()) {
            throw new BusinessException("카드 사용액 %,d원과 전표의 %s %,d원이 다릅니다. 금액을 맞추거나 연결을 풀고 다시 만들어주세요."
                    .formatted(links.amount(), links.payableAccount(), payable));
        }
    }

    /** 카드대금은 이미 비용으로 적은 돈이다. 차변에 다른 계정이 있으면 비용이 두 번 들어간다. */
    private void checkPayment(CardVoucherMapper.Payment payment, TransferForm form) {
        boolean other = form.getRows().stream().map(row -> row.getDebit()).filter(line -> !line.isEmpty())
                .anyMatch(line -> !payment.payableAccount().equals(line.getAccountName()));
        if (other) {
            throw new BusinessException("카드대금 전표의 차변에는 " + payment.payableAccount()
                    + "만 쓸 수 있습니다. 카드로 쓴 비용은 카드 사용 전표에 이미 들어 있습니다.");
        }
        long amount = net(form).getOrDefault(payment.payableAccount(), 0L);
        if (amount <= 0) {
            throw new BusinessException("카드대금 금액을 확인해주세요.");
        }
        periodGuard.requireOpen(form.getWrittenOn());
        mapper.updatePayment(payment.documentId(), form.getWrittenOn(), amount);   // 초안에서 고친 날짜와 금액을 따른다
    }

    private void checkReversal(CardVoucherMapper.Reversal reversal, TransferForm form) {
        requireReversible(reversal);
        TransferForm original = new TransferForm();
        original.setRows(voucherMapper.findTransferRows(reversal.originalDocumentId()));
        Map<String, Long> expected = net(original);
        expected.replaceAll((account, amount) -> -amount);
        if (!expected.equals(net(form))) {
            throw new BusinessException("취소 전표는 원래 전표의 차변과 대변을 뒤집은 것과 같아야 합니다. 계정과목과 금액을 확인해주세요.");
        }
    }

    /** 취소 전표가 승인되면 카드 내역이 풀려 새 전표를 만들 수 있다. */
    public void afterApproved(Long documentId, Long userId) {
        CardVoucherMapper.Reversal reversal = mapper.findReversal(documentId);
        if (reversal == null) {
            return;
        }
        requireReversible(reversal);
        List<Long> ids = mapper.findTransactionIds(reversal.originalDocumentId());
        mapper.release(reversal.originalDocumentId(), "취소 전표 승인: " + reversal.reason());
        ids.forEach(id -> auditService.record("TRANSACTION", id, userId, "취소 전표 승인으로 전표 연결 풀림",
                Map.of("전표", reversal.originalDocumentId()), null, reversal.reason()));
    }

    private void requireReversible(CardVoucherMapper.Reversal reversal) {
        if (reversal.originalStatus() != DocumentStatus.APPROVED) {
            throw new BusinessException("승인된 전표만 취소할 수 있습니다.");
        }
        CardVoucherMapper.Payment payment = mapper.findPayment(reversal.originalDocumentId());
        periodGuard.requireOpen(payment != null ? List.of(payment.paidOn()) : usedDays(reversal.originalDocumentId()));
    }

    /** 복사하면 같은 비용이 두 번 들어간 전표가 된다. */
    public void beforeCopy(Long documentId) {
        if (mapper.findLinks(documentId).total() > 0 || mapper.findPayment(documentId) != null || mapper.findReversal(documentId) != null) {
            throw new BusinessException("카드 내역으로 만든 전표는 복사할 수 없습니다. 잘못되었으면 회계전표에서 취소 전표를 만들어주세요.");
        }
    }

    private List<LocalDate> usedDays(Long documentId) {
        return transactionMapper.findByIds(mapper.findTransactionIds(documentId)).stream().map(CardTransaction::getUsedOn).toList();
    }

    /** 계정마다 차변에서 대변을 뺀 금액. 0원이 된 계정은 뺀다. */
    private Map<String, Long> net(TransferForm form) {
        Map<String, Long> net = new TreeMap<>();
        form.getRows().forEach(row -> {
            add(net, row.getDebit(), 1);
            add(net, row.getCredit(), -1);
        });
        net.values().removeIf(amount -> amount == 0);
        return net;
    }

    private void add(Map<String, Long> net, VoucherLine line, int sign) {
        if (line.getAccountName() != null) {
            net.merge(line.getAccountName().strip(), sign * line.amountOrZero(), Long::sum);
        }
    }
}