package com.company.approval.document;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** documents 테이블 한 행. 문서 6종의 공통 정보다. */
public class Document {

    private Long id;
    private DocumentType docType;
    private String docNo;
    private DocumentStatus status = DocumentStatus.DRAFT;
    private Long writerId;
    private String writerName;
    private String writerPosition;
    private LocalDate writtenOn;
    private long totalAmount;
    private int version;
    private String title;
    private OffsetDateTime submittedAt;
    private Long approverId;  // 결재라인에서 정한 사장님. 비어 있으면 사장님 누구나 승인한다
    private boolean needsApproval = true;   // 아니면 마지막 접수로 결재가 끝난다
    private int photoCount;   // 문서함 목록에서만 채운다

    /** 작성 중이거나 반려된 문서만 고칠 수 있다. */
    public boolean isEditable() {
        return status == DocumentStatus.DRAFT || status == DocumentStatus.REJECTED;
    }

    public boolean isReceiving() { return status == DocumentStatus.RECEIVING; }
    public boolean isPending() { return status == DocumentStatus.PENDING; }
    public boolean isApproved() { return status == DocumentStatus.APPROVED; }
    public boolean isRejected() { return status == DocumentStatus.REJECTED; }

    /** 이 사장님이 결재할 차례인지. 사장님 권한이 있는지는 부르는 쪽에서 먼저 확인한다. */
    public boolean isWaitingFor(Long ceoId) {
        return isPending() && (approverId == null || approverId.equals(ceoId));
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public DocumentType getDocType() { return docType; }
    public void setDocType(DocumentType docType) { this.docType = docType; }

    public String getDocNo() { return docNo; }
    public void setDocNo(String docNo) { this.docNo = docNo; }

    public DocumentStatus getStatus() { return status; }
    public void setStatus(DocumentStatus status) { this.status = status; }

    public Long getWriterId() { return writerId; }
    public void setWriterId(Long writerId) { this.writerId = writerId; }

    public String getWriterName() { return writerName; }
    public void setWriterName(String writerName) { this.writerName = writerName; }

    public String getWriterPosition() { return writerPosition; }
    public void setWriterPosition(String writerPosition) { this.writerPosition = writerPosition; }

    public LocalDate getWrittenOn() { return writtenOn; }
    public void setWrittenOn(LocalDate writtenOn) { this.writtenOn = writtenOn; }

    public long getTotalAmount() { return totalAmount; }
    public void setTotalAmount(long totalAmount) { this.totalAmount = totalAmount; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }

    public String getTitle() { return title == null ? "" : title; }
    public void setTitle(String title) { this.title = title; }

    public OffsetDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(OffsetDateTime submittedAt) { this.submittedAt = submittedAt; }

    public Long getApproverId() { return approverId; }
    public void setApproverId(Long approverId) { this.approverId = approverId; }

    public boolean isNeedsApproval() { return needsApproval; }
    public void setNeedsApproval(boolean needsApproval) { this.needsApproval = needsApproval; }

    public int getPhotoCount() { return photoCount; }
    public void setPhotoCount(int photoCount) { this.photoCount = photoCount; }
}
