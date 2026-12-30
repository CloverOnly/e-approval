package com.company.approval.document;

import java.util.Locale;

public enum DocumentType {

    TRIP("출장신청서", "출장", "출장을"),
    LEAVE("휴가신청서", "휴가", "휴가를"),
    PURCHASE("구매신청서", "구매", "구매를"),
    DEPOSIT("입금전표", "입금", null),
    PAYMENT("출금전표", "출금", null),
    TRANSFER("대체전표", "대체", null);

    private final String label;
    private final String prefix;   // 문서번호 앞부분
    private final String object;   // "출장을 신청하오니"에 들어갈 말

    DocumentType(String label, String prefix, String object) {
        this.label = label;
        this.prefix = prefix;
        this.object = object;
    }

    /** 주소에 쓰는 소문자 이름을 바꾼다. 검색에서 "전체"를 고르면 빈 값이 온다. */
    public static DocumentType fromPath(String path) {
        return path.isBlank() ? null : valueOf(path.toUpperCase(Locale.ROOT));
    }

    public String getPath() { return name().toLowerCase(Locale.ROOT); }
    public String getLabel() { return label; }
    public String getPrefix() { return prefix; }
    public String getObject() { return object; }
    public boolean isVoucher() { return this == DEPOSIT || this == PAYMENT || this == TRANSFER; }
}
