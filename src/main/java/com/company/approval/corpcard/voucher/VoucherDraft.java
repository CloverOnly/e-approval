package com.company.approval.corpcard.voucher;

import com.company.approval.common.BusinessException;
import com.company.approval.corpcard.CardTransaction;
import com.company.approval.corpcard.VatStatus;
import com.company.approval.voucher.TransferForm;
import com.company.approval.voucher.TransferRow;
import com.company.approval.voucher.VoucherLine;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 카드 내역을 차변과 대변으로 바꾼다.
 * 쓴 금액은 차변의 비용과 대변의 카드 채무가 되고, 취소는 반대쪽에 적는다. 전표에는 음수를 쓸 수 없기 때문이다.
 */
final class VoucherDraft {

    private static final int MAX_ROWS = 8;   // 대체전표 양식의 줄 수
    private static final int DESCRIPTION_LENGTH = 100;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM.dd");

    /** 금액이 양수면 차변, 음수면 대변에 적을 한 줄. */
    private record Entry(String account, String description, long amount) {}

    private VoucherDraft() {
    }

    static TransferForm of(List<CardTransaction> transactions, String payableAccount, String vatAccount) {
        List<Entry> entries = entries(transactions, vatAccount);
        String month = transactions.get(0).getUsedOn().getMonthValue() + "월 법인카드 " + transactions.size() + "건";
        long payable = transactions.stream().mapToLong(CardTransaction::getAmount).sum();
        if (payable != 0) {
            entries.add(new Entry(payableAccount, transactions.size() == 1 ? description(transactions.get(0)) : month, -payable));
        }
        TransferForm form = toForm(entries);
        if (form.getTotal() == 0) {
            throw new BusinessException("고른 내역의 금액이 서로 상쇄되어 전표에 적을 금액이 없습니다.");
        }
        form.setWrittenOn(transactions.get(transactions.size() - 1).getUsedOn());   // 비용은 카드를 쓴 달에 적는다
        return form;
    }

    /** 줄이 모자라면 계정과목마다 합쳐 적는다. 내역 하나하나는 전표에 연결된 목록에서 본다. */
    private static List<Entry> entries(List<CardTransaction> transactions, String vatAccount) {
        List<Entry> each = new ArrayList<>();
        transactions.forEach(t -> each.add(new Entry(t.getAccountName(), description(t), expense(t))));
        Map<String, Long> sums = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        transactions.forEach(t -> {
            sums.merge(t.getAccountName(), expense(t), Long::sum);
            counts.merge(t.getAccountName(), 1, Integer::sum);
        });
        long vat = transactions.stream().mapToLong(VoucherDraft::vat).sum();
        List<Entry> result = each;
        // 부가세와 카드 채무도 한 줄씩 쓴다
        if (each.size() > MAX_ROWS - 2) {
            result = new ArrayList<>();
            for (Map.Entry<String, Long> sum : sums.entrySet()) {
                result.add(new Entry(sum.getKey(), "법인카드 사용 " + counts.get(sum.getKey()) + "건", sum.getValue()));
            }
            if (result.size() > MAX_ROWS - 2) {
                throw new BusinessException("계정과목이 " + result.size() + "가지라 전표 한 장에 들어가지 않습니다. 나눠서 만들어주세요.");
            }
        }
        if (vat != 0) {
            result.add(new Entry(vatAccount, "부가세", vat));
        }
        return result;
    }

    private static TransferForm toForm(List<Entry> entries) {
        List<VoucherLine> debits = new ArrayList<>();
        List<VoucherLine> credits = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.amount() != 0) {
                VoucherLine line = new VoucherLine();
                line.setAccountName(entry.account());
                line.setDescription(entry.description());
                line.setAmount(Math.abs(entry.amount()));
                (entry.amount() > 0 ? debits : credits).add(line);
            }
        }
        TransferForm form = new TransferForm();
        for (int i = 0; i < Math.max(debits.size(), credits.size()); i++) {
            TransferRow row = new TransferRow();
            if (i < debits.size()) {
                row.setDebit(debits.get(i));
            }
            if (i < credits.size()) {
                row.setCredit(credits.get(i));
            }
            form.getRows().add(row);
        }
        return form;
    }

    /** 원래 전표의 차변과 대변을 바꾼다. */
    static TransferForm reverse(TransferForm original) {
        TransferForm form = new TransferForm();
        original.getRows().forEach(source -> {
            TransferRow row = new TransferRow();
            row.setDebit(canceled(source.getCredit()));
            row.setCredit(canceled(source.getDebit()));
            form.getRows().add(row);
        });
        return form;
    }

    private static VoucherLine canceled(VoucherLine source) {
        VoucherLine line = new VoucherLine();
        if (!source.isEmpty()) {
            line.setAccountName(source.getAccountName());
            line.setAmount(source.getAmount());
            line.setDescription(limit("[취소] " + (source.getDescription() == null ? "" : source.getDescription())));
        }
        return line;
    }

    static long vat(CardTransaction t) {
        return t.getVatStatus() == VatStatus.DEDUCTIBLE && t.getVatAmount() != null ? t.getVatAmount() : 0;
    }

    private static long expense(CardTransaction t) {
        return t.getAmount() - vat(t);
    }

    static String description(CardTransaction t) {
        String text = t.getUsedOn().format(DAY) + " " + (t.getMerchantName() == null ? "" : t.getMerchantName())
                + (t.isCanceled() ? " " + t.getKind().getLabel() : "") + (t.getPurpose() == null ? "" : " " + t.getPurpose());
        return limit(text);
    }

    private static String limit(String text) {
        return text.length() <= DESCRIPTION_LENGTH ? text : text.substring(0, DESCRIPTION_LENGTH - 1) + "…";
    }
}