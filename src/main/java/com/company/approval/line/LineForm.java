package com.company.approval.line;

import com.company.approval.document.DocumentType;

/** 결재라인 등록 화면의 입력값. */
public class LineForm {

    /** 사장님 승인 칸에서 "없음"을 고르면 오는 값. 아무것도 고르지 않은 것과 구분한다. */
    public static final long WITHOUT_APPROVAL = 0;

    private DocumentType type;
    private Long approverId;

    public DocumentType getType() { return type; }
    public void setType(DocumentType type) { this.type = type; }

    public boolean isWithoutApproval() { return approverId != null && approverId == WITHOUT_APPROVAL; }

    public Long getApproverId() { return approverId; }
    public void setApproverId(Long approverId) { this.approverId = approverId; }
}
