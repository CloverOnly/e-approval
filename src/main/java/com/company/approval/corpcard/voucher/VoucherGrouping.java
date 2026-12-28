package com.company.approval.corpcard.voucher;

/** 고른 내역을 전표로 나누는 방법. 어느 방법이든 달이 다르면 전표도 나눈다. */
public enum VoucherGrouping {

    ONE("하나로"), EACH("내역마다"), BY_USER("사용자별"), BY_CARD("카드별");

    private final String label;

    VoucherGrouping(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}