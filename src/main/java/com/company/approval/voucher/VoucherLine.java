package com.company.approval.voucher;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.NumberFormat;

/** 전표의 한쪽 한 줄: 계정과목, 적요, 금액. */
public class VoucherLine {

    @Size(max = 50, message = "계정과목은 50자까지 쓸 수 있습니다.")
    private String accountName;

    @Size(max = 100, message = "적요는 100자까지 쓸 수 있습니다.")
    private String description;

    @NumberFormat(pattern = "#,##0")
    @Min(value = 0, message = "금액은 0원 이상이어야 합니다.")
    @Max(value = 99_999_999_999L, message = "금액이 너무 큽니다.")
    private Long amount;

    public boolean isEmpty() {
        return accountName == null && description == null && amount == null;
    }

    /** 금액을 썼으면 계정과목도 있어야 한다. */
    public boolean isComplete() {
        return isEmpty() || (accountName != null && amount != null && amount > 0);
    }

    public long amountOrZero() {
        return amount == null ? 0 : amount;
    }

    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Long getAmount() { return amount; }
    public void setAmount(Long amount) { this.amount = amount; }
}
