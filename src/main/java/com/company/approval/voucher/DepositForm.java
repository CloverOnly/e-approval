package com.company.approval.voucher;

import com.company.approval.document.DocumentForm;
import com.company.approval.document.OnSubmit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

/** 입금전표. 출금전표와 반대로 계정과목이 대변이고, 내역의 계정과목은 상대과목(차변)이다. */
public class DepositForm extends DocumentForm {

    @NotBlank(message = "계정과목을 입력해주세요.", groups = OnSubmit.class)
    @Size(max = 50, message = "계정과목은 50자까지 쓸 수 있습니다.")
    private String accountName;

    @Size(max = 100, message = "입금처는 100자까지 쓸 수 있습니다.")
    private String payer;

    @Valid
    @Size(max = 8, message = "내역은 8줄까지 쓸 수 있습니다.")
    private List<VoucherLine> lines = new ArrayList<>();

    @AssertTrue(message = "입금 내역의 상대과목과 금액을 모두 입력해주세요.", groups = OnSubmit.class)
    public boolean isLinesComplete() {
        return getTotal() > 0 && lines.stream().allMatch(VoucherLine::isComplete);
    }

    @Override
    public long getTotal() {
        return lines.stream().mapToLong(VoucherLine::amountOrZero).sum();
    }

    @Override
    public String summary() {
        return text(accountName) + " " + (lines.isEmpty() ? "" : text(lines.getFirst().getDescription()));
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

    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }

    public String getPayer() { return payer; }
    public void setPayer(String payer) { this.payer = payer; }

    public List<VoucherLine> getLines() { return lines; }
    public void setLines(List<VoucherLine> lines) { this.lines = lines; }
}
