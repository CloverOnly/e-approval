package com.company.approval.document;

import com.company.approval.approval.Approval;
import com.company.approval.attachment.Attachment;
import com.company.approval.receipt.Receipt;
import com.company.approval.user.User;
import java.util.List;

/**
 * 상세 화면과 PDF에 필요한 문서 한 건의 전체 내용. decision은 마지막 승인·반려 기록이며 없으면 null이다.
 * receipts는 접수 기록이다. 아직 접수하지 않았으면 서명이 빈 칸 하나를 담는다.
 */
public record DocumentView(Document document, DocumentForm form, List<Attachment> photos, Approval decision,
                           List<Receipt> receipts) {

    /** 접수 권한이 있으면 누구나 접수한다. 본인이 쓴 문서도 접수할 수 있다. */
    public boolean canReceive(User user) {
        return document.isReceiving() && user.isReceiver();
    }
}