package com.company.approval.document;

public enum DocumentStatus {

    DRAFT("작성 중"),
    RECEIVING("접수 대기"),
    PENDING("결재 대기"),
    APPROVED("승인"),
    REJECTED("반려");

    private final String label;

    DocumentStatus(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
