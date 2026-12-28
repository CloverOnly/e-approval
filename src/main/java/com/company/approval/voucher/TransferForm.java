package com.company.approval.voucher;

import com.company.approval.document.DocumentForm;
import com.company.approval.document.OnSubmit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

public class TransferForm extends DocumentForm {

    @Valid
    @Size(max = 8, message = "차변과 대변은 8줄까지 쓸 수 있습니다.")
    private List<TransferRow> rows = new ArrayList<>();

    @AssertTrue(message = "차변과 대변 합계가 달라 올릴 수 없습니다. 금액을 확인해주세요.", groups = OnSubmit.class)
    public boolean isBalanced() {
        return getTotal() == getCreditTotal();
    }

    @AssertTrue(message = "차변과 대변의 계정과목과 금액을 모두 입력해주세요.", groups = OnSubmit.class)
    public boolean isRowsComplete() {
        return getTotal() > 0
                && rows.stream().allMatch(row -> row.getDebit().isComplete() && row.getCredit().isComplete());
    }

    /** 문서의 합계는 차변 합계로 한다. 상신된 문서는 대변 합계와 같다. */
    @Override
    public long getTotal() {
        return rows.stream().mapToLong(row -> row.getDebit().amountOrZero()).sum();
    }

    public long getCreditTotal() {
        return rows.stream().mapToLong(row -> row.getCredit().amountOrZero()).sum();
    }

    @Override
    public String summary() {
        return rows.isEmpty() ? "" : text(rows.getFirst().getDebit().getAccountName())
                + " / " + text(rows.getFirst().getCredit().getAccountName());
    }

    @Override
    public void removeEmptyLines() {
        rows.removeIf(TransferRow::isEmpty);
    }

    @Override
    public void addBlankLine() {
        if (rows.isEmpty()) {
            rows.add(new TransferRow());
        }
    }

    public List<TransferRow> getRows() { return rows; }
    public void setRows(List<TransferRow> rows) { this.rows = rows; }
}
