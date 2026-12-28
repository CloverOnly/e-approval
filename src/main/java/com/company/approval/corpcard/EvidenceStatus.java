package com.company.approval.corpcard;

/** 영수증 제출 상태. 세법상 적격 여부(ProofStatus)와는 따로 관리한다. */
public enum EvidenceStatus {

    NONE("미제출"),
    SUBMITTED("제출 완료"),
    NEEDS_REVIEW("검토 필요"),
    SUPPLEMENT("보완 요청"),
    LOST("분실 사유 등록"),
    REVIEWED("검토 완료");

    private final String label;

    EvidenceStatus(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
