package com.company.approval.corpcard;

/** 세법상 적격증빙인지. 파일을 올려도 저절로 바뀌지 않는다. */
public enum ProofStatus {

    UNKNOWN("미확인"),
    QUALIFIED("적격"),
    NOT_QUALIFIED("비적격"),
    ASK_TAX_OFFICE("세무사무실 확인");

    private final String label;

    ProofStatus(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
