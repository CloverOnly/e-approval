package com.company.approval.leave;

public enum LeaveKind {

    ANNUAL("연차", true),
    AM_HALF("오전 반차", true),
    PM_HALF("오후 반차", true),
    CONDOLENCE("경조", false),
    SICK("병가", false),
    OTHER("기타", false);

    private final String label;
    private final boolean deducted;   // 연차에서 빼는 종류인지

    LeaveKind(String label, boolean deducted) {
        this.label = label;
        this.deducted = deducted;
    }

    public String getLabel() { return label; }
    public boolean isDeducted() { return deducted; }
    public boolean isHalf() { return this == AM_HALF || this == PM_HALF; }
}
