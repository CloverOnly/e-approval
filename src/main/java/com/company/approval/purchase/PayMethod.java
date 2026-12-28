package com.company.approval.purchase;

public enum PayMethod {

    CORPORATE_CARD("법인카드"),
    TRANSFER("계좌이체"),
    OTHER("기타");

    private final String label;

    PayMethod(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
