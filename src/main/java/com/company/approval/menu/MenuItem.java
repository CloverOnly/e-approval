package com.company.approval.menu;

/**
 * 숨기거나 표시할 수 있는 왼쪽 메뉴. 메뉴를 더하면 fragments.html과 여기에 함께 넣는다.
 * 메뉴 관리는 숨기면 되돌릴 길이 없어지므로 넣지 않는다.
 */
public enum MenuItem {

    HOME("기본", "대시보드"),
    NOTICE("기본", "공지사항"),

    // 신청서와 전표는 DocumentType과 이름이 같아야 한다
    TRIP("공통", "출장신청서"),
    LEAVE("공통", "휴가신청서"),
    PURCHASE("공통", "구매신청서"),
    DEPOSIT("공통", "입금전표"),
    PAYMENT("공통", "출금전표"),
    TRANSFER("공통", "대체전표"),

    MY_DOCUMENTS("문서함", "내 문서"),
    RECEIPTS("문서함", "접수함"),
    APPROVALS("문서함", "결재할 문서"),
    APPROVALS_DONE("문서함", "처리한 문서"),
    ALL_DOCUMENTS("문서함", "전체 문서"),

    MY_LEAVE("인사", "내 연차"),
    PROFILE("인사", "내 인사카드"),
    LEAVE_ADMIN("인사", "연차 관리"),
    HOLIDAYS("인사", "공휴일 관리"),

    MY_CARDS("회계관리", "내 카드 내역"),
    ACCOUNTS("회계관리", "계정과목"),
    COUNTER_ACCOUNTS("회계관리", "상대과목"),
    VENDORS("회계관리", "거래처"),
    CARDS("회계관리", "법인카드"),
    TRANSACTIONS("회계관리", "카드 이용내역"),
    EVIDENCES("회계관리", "증빙자료"),
    VOUCHERS("회계관리", "회계전표"),
    PERIODS("회계관리", "월별 마감"),
    EXPORTS("회계관리", "제출자료"),
    ACCOUNTING_SETTINGS("회계관리", "회계 설정"),
    ACCOUNTING_AUDIT("회계관리", "회계 이력"),
    SETTLEMENT("회계관리", "월 지출 정산"),

    USERS("시스템 관리", "사용자·권한"),
    LINES("시스템 관리", "결재라인");

    private final String group;
    private final String label;

    MenuItem(String group, String label) {
        this.group = group;
        this.label = label;
    }

    public String getGroup() { return group; }
    public String getLabel() { return label; }
}
