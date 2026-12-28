package com.company.approval.accounting;

import java.util.Arrays;

/** 회계 메뉴에서 관리하는 목록의 종류. */
public enum AccountKind {

    ACCOUNT("계정과목", "accounts",
            "입금·출금전표의 계정과목 칸과 대체전표의 차변·대변 칸에서 고를 수 있는 목록입니다."),
    COUNTER("상대과목", "counter-accounts",
            "입금·출금전표의 상대과목 칸에서 고를 수 있는 목록입니다. 돈이 들어오거나 나간 곳(보통예금, 현금 등)을 등록하세요.");

    private final String label;
    private final String path;   // 주소에 쓰는 이름
    private final String description;

    AccountKind(String label, String path, String description) {
        this.label = label;
        this.path = path;
        this.description = description;
    }

    public static AccountKind fromPath(String path) {
        return Arrays.stream(values()).filter(kind -> kind.path.equals(path)).findFirst().orElseThrow();
    }

    public String getLabel() { return label; }
    public String getPath() { return path; }
    public String getDescription() { return description; }
}
