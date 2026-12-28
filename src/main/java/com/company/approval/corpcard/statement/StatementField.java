package com.company.approval.corpcard.statement;

import java.util.List;

/** 명세서에서 읽을 항목. words는 제목 줄에서 열을 짐작할 때 쓰는 말이다. 앞에 있는 항목부터 짝을 찾는다. */
public enum StatementField {

    USED_ON("사용일자", true, "이용일자", "사용일자", "이용일", "사용일", "승인일자", "승인일", "거래일자", "거래일"),
    APPROVAL_NO("승인번호", false, "승인번호"),
    CARD("카드번호", false, "카드번호", "이용카드", "카드"),
    BUSINESS_NO("사업자등록번호", false, "사업자등록번호", "사업자번호"),
    MERCHANT("가맹점명", false, "가맹점명", "가맹점", "이용하신곳", "이용처", "사용처"),
    FOREIGN_AMOUNT("외화 금액", false, "외화금액", "현지금액", "해외이용금액"),
    SUPPLY("공급가액", false, "공급가액", "공급가"),
    VAT("부가세", false, "부가가치세", "부가세", "세액"),
    CURRENCY("결제 통화", false, "통화"),
    CANCEL("승인·취소 구분", false, "취소여부", "승인구분", "취소구분", "매출구분", "승인취소", "취소", "상태"),
    AMOUNT("결제금액(원)", true, "납부하실금액", "이용금액", "승인금액", "결제금액", "사용금액", "청구금액", "거래금액", "합계금액", "금액");

    private final String label;
    private final boolean required;
    private final List<String> words;

    StatementField(String label, boolean required, String... words) {
        this.label = label;
        this.required = required;
        this.words = List.of(words);
    }

    public String getLabel() { return label; }
    public boolean isRequired() { return required; }
    public List<String> getWords() { return words; }
}