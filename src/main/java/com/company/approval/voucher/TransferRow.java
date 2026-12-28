package com.company.approval.voucher;

import jakarta.validation.Valid;

/** 대체전표에서 나란히 쓰는 차변과 대변 한 줄. */
public class TransferRow {

    @Valid
    private VoucherLine debit = new VoucherLine();
    @Valid
    private VoucherLine credit = new VoucherLine();

    public boolean isEmpty() {
        return debit.isEmpty() && credit.isEmpty();
    }

    public VoucherLine getDebit() { return debit; }
    public void setDebit(VoucherLine debit) { this.debit = debit; }

    public VoucherLine getCredit() { return credit; }
    public void setCredit(VoucherLine credit) { this.credit = credit; }
}
