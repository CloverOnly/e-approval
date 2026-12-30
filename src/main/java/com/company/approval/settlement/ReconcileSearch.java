package com.company.approval.settlement;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/** 거래내역 대조의 조회조건. 비어 있는 조건은 쓰지 않는다. */
public class ReconcileSearch {

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;
    private String holder;   // 카드 담당자
    private Boolean receipt;
    private VoucherMatch match;

    public LocalDate getFrom() { return from; }
    public void setFrom(LocalDate from) { this.from = from; }

    public LocalDate getTo() { return to; }
    public void setTo(LocalDate to) { this.to = to; }

    public String getHolder() { return holder; }
    public void setHolder(String holder) { this.holder = holder; }

    public Boolean getReceipt() { return receipt; }
    public void setReceipt(Boolean receipt) { this.receipt = receipt; }

    public VoucherMatch getMatch() { return match; }
    public void setMatch(VoucherMatch match) { this.match = match; }
}
