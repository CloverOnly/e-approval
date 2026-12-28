package com.company.approval.evidence;

/** 올린 파일의 종류. 종류만으로 적격증빙인지 판단하지 않는다. */
public enum EvidenceKind {

    CARD_SLIP("카드 매출전표"),
    TAX_INVOICE("세금계산서"),
    CASH_RECEIPT("현금영수증"),
    SIMPLE("간이영수증"),
    STATEMENT("소명자료"),
    OTHER("기타");

    private final String label;

    EvidenceKind(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}