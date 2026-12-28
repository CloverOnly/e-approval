package com.company.approval.trip;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.NumberFormat;

/** 예상 경비 한 줄. */
public class TripExpense {

    @Size(max = 30, message = "항목은 30자까지 쓸 수 있습니다.")
    private String itemName;

    @NumberFormat(pattern = "#,##0")
    @Min(value = 0, message = "금액은 0원 이상이어야 합니다.")
    @Max(value = 99_999_999_999L, message = "금액이 너무 큽니다.")
    private Long amount;

    @Size(max = 200, message = "산출 내역은 200자까지 쓸 수 있습니다.")
    private String note;

    public boolean isEmpty() {
        return itemName == null && amount == null && note == null;
    }

    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }

    public Long getAmount() { return amount; }
    public void setAmount(Long amount) { this.amount = amount; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
