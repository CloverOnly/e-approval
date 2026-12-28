package com.company.approval.evidence;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.NumberFormat;

/** 영수증 한 장. 입력값이면서 evidences 테이블 한 행이다. transactionId가 비어 있으면 먼저 올린 영수증이다. */
public class Evidence {

    private Long id;
    private Long ownerId;
    private String ownerName;
    private Long transactionId;
    private EvidenceKind kind = EvidenceKind.CARD_SLIP;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate usedOn;
    private String approvalNo;
    private String merchantName;
    @NumberFormat(pattern = "#,##0")
    private Long amount;
    private String purpose;
    private String originalName;
    private String storedName;
    private String contentType;
    private long sizeBytes;
    private String sha256;
    private String matchType;
    private OffsetDateTime createdAt;

    public boolean isPdf() { return "application/pdf".equals(contentType); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }

    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }

    public Long getTransactionId() { return transactionId; }
    public void setTransactionId(Long transactionId) { this.transactionId = transactionId; }

    public EvidenceKind getKind() { return kind; }
    public void setKind(EvidenceKind kind) { this.kind = kind; }

    public LocalDate getUsedOn() { return usedOn; }
    public void setUsedOn(LocalDate usedOn) { this.usedOn = usedOn; }

    public String getApprovalNo() { return approvalNo; }
    public void setApprovalNo(String approvalNo) { this.approvalNo = approvalNo; }

    public String getMerchantName() { return merchantName; }
    public void setMerchantName(String merchantName) { this.merchantName = merchantName; }

    public Long getAmount() { return amount; }
    public void setAmount(Long amount) { this.amount = amount; }

    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getOriginalName() { return originalName; }
    public void setOriginalName(String originalName) { this.originalName = originalName; }

    public String getStoredName() { return storedName; }
    public void setStoredName(String storedName) { this.storedName = storedName; }

    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }

    public long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(long sizeBytes) { this.sizeBytes = sizeBytes; }

    public String getSha256() { return sha256; }
    public void setSha256(String sha256) { this.sha256 = sha256; }

    public String getMatchType() { return matchType; }
    public void setMatchType(String matchType) { this.matchType = matchType; }

    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}