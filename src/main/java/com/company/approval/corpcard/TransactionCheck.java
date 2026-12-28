package com.company.approval.corpcard;

/** 월 마감 전에 확인할 내역. 조건은 TransactionMapper.xml에 있고, 카드 이용내역의 검색에서도 고를 수 있다. */
public enum TransactionCheck {

    NO_USER("사용자 미지정"),
    MISSING_EVIDENCE("영수증 미제출·보완 중"),
    UNREVIEWED("증빙 검토 안 끝남"),
    NO_PURPOSE("사용 목적 없음"),
    NO_ACCOUNT("계정과목 없음"),
    NO_VOUCHER("전표 없음"),
    NOT_APPROVED("전표 결재 안 끝남"),
    UNMATCHED_CANCEL("원래 거래를 못 찾은 취소"),
    OVER_CANCEL("승인보다 큰 취소"),
    DUPLICATE("중복 의심 (같은 카드·날짜·가맹점·금액)");

    private final String label;

    TransactionCheck(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}