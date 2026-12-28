package com.company.approval.receipt;

import java.time.OffsetDateTime;

/** 문서 한 건의 접수 단계 하나. receivedAt이 비어 있으면 아직 접수하지 않았다. */
public class Receipt {

    private int stepNo;
    private Long receiverId;
    private String receiverName;
    private String signature;
    private OffsetDateTime receivedAt;

    public boolean isReceived() { return receivedAt != null; }

    public int getStepNo() { return stepNo; }
    public void setStepNo(int stepNo) { this.stepNo = stepNo; }

    public Long getReceiverId() { return receiverId; }
    public void setReceiverId(Long receiverId) { this.receiverId = receiverId; }

    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }

    public String getSignature() { return signature; }
    public void setSignature(String signature) { this.signature = signature; }

    public OffsetDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(OffsetDateTime receivedAt) { this.receivedAt = receivedAt; }
}
