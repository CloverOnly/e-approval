package com.company.approval.settlement;

/** 거래내역을 출금전표와 비교한 결과. */
public enum VoucherMatch {

    MISSING("출금전표 없음"),
    MATCHED("출금전표 있음"),
    CANCELED("취소 거래");   // 취소 줄과 전액 취소된 승인. 전표가 필요 없다

    private final String label;

    VoucherMatch(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
