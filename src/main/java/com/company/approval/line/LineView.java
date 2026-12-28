package com.company.approval.line;

import com.company.approval.document.DocumentType;
import com.company.approval.user.User;

/** 목록에 보여줄 결재라인 한 건. withoutApproval이면 접수로 끝난다. 아닌데 approver가 null이면 사장님 누구나 승인한다. */
public record LineView(DocumentType type, User approver, boolean withoutApproval) {
}
