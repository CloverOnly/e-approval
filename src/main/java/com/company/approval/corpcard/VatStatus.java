package com.company.approval.corpcard;

/** 부가세를 공제받는지. 회계 담당자만 정하고 시스템이 추측하지 않는다. */
public enum VatStatus {

    UNKNOWN("미확인"),
    DEDUCTIBLE("공제"),
    NON_DEDUCTIBLE("불공제");

    private final String label;

    VatStatus(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
