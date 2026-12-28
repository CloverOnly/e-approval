package com.company.approval.corpcard;

/** 회계 담당자가 정하는 값. 정하지 않으면 비어 있다. */
public enum AccountingSetting {

    PAYABLE_ACCOUNT("카드 채무 계정", "카드를 쓸 때 생기는 채무입니다. 예: 미지급금", false),
    VAT_ACCOUNT("부가세 계정", "공제받을 부가세를 적는 계정입니다.", false),
    BANK_ACCOUNT("예금 계정", "카드대금이 나가는 통장의 계정입니다. 출금전표의 분개에서 대변으로도 씁니다. 예: 보통예금", false),
    MATCH_DAYS("영수증 후보 날짜 차이(일)", "금액이 같고 날짜가 이만큼 안에 있는 영수증을 후보로 보여줍니다. 비워 두면 3일입니다.", true),
    RETENTION_YEARS("보존 기간(년)", "세무사무실에 확인한 기간을 적어 두세요. 자동으로 지우지는 않습니다.", true);

    private final String label;
    private final String description;
    private final boolean number;

    AccountingSetting(String label, String description, boolean number) {
        this.label = label;
        this.description = description;
        this.number = number;
    }

    public String getLabel() { return label; }
    public String getDescription() { return description; }
    public boolean isNumber() { return number; }
}