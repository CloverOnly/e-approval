package com.company.approval.voucher;

import com.company.approval.document.DocumentForm;
import com.company.approval.document.OnSubmit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

/** 출금전표. 내역의 계정과목은 차변이다. 예전 양식은 위쪽에 계정과목(차변)과 지급처가 있고 내역이 상대과목(대변)이었다. */
public class PaymentForm extends DocumentForm {

    // 예전 양식으로 쓴 전표를 그대로 보여줄 때만 쓴다. 화면에서 받지 않으므로 public setter가 없다
    private boolean oldFormat;
    private String accountName;
    private String payee;

    @Valid
    @Size(max = 8, message = "내역은 8줄까지 쓸 수 있습니다.")
    private List<VoucherLine> lines = new ArrayList<>();

    @AssertTrue(message = "출금 내역의 계정과목과 금액을 모두 입력해주세요.", groups = OnSubmit.class)
    public boolean isLinesComplete() {
        return getTotal() > 0 && lines.stream().allMatch(VoucherLine::isComplete);
    }

    @Override
    public long getTotal() {
        return lines.stream().mapToLong(VoucherLine::amountOrZero).sum();
    }

    @Override
    public String summary() {
        return lines.isEmpty() ? "" : text(lines.getFirst().getAccountName()) + " " + text(lines.getFirst().getDescription());
    }

    /** 예전 양식을 고치거나 복사하면 새 양식이 된다. 위쪽의 계정과목을 내역으로 옮기고 상대과목과 지급처는 버린다. */
    @Override
    public void prepareForEdit() {
        if (oldFormat) {
            lines.forEach(line -> line.setAccountName(accountName));
            oldFormat = false;
            accountName = null;
            payee = null;
        }
    }

    void markOldFormat() {
        oldFormat = true;
    }

    @Override
    public void removeEmptyLines() {
        lines.removeIf(VoucherLine::isEmpty);
    }

    @Override
    public void addBlankLine() {
        if (lines.isEmpty()) {
            lines.add(new VoucherLine());
        }
    }

    public boolean isOldFormat() { return oldFormat; }
    public String getAccountName() { return accountName; }
    public String getPayee() { return payee; }

    public List<VoucherLine> getLines() { return lines; }
    public void setLines(List<VoucherLine> lines) { this.lines = lines; }
}
