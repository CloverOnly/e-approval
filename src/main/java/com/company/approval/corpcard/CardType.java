package com.company.approval.corpcard;

/** 한 사람이 쓰는 카드인지, 여럿이 함께 쓰는 카드인지. */
public enum CardType {

    PERSONAL("개인 지정"),
    SHARED("공용");

    private final String label;

    CardType(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
