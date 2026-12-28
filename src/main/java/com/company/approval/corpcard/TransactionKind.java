package com.company.approval.corpcard;

/** 카드 거래의 종류. 취소 금액은 음수로 저장한다. */
public enum TransactionKind {

    APPROVAL("승인"),
    CANCEL("취소"),
    PARTIAL_CANCEL("부분 취소");

    private final String label;

    TransactionKind(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
