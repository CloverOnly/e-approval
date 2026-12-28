package com.company.approval.corpcard.statement;

import java.time.OffsetDateTime;

/** card_statements 테이블 한 행. */
public class CardStatement {

    private Long id;
    private String issuer;
    private String originalName;
    private String storedName;
    private String sha256;
    private String status;
    private String mapping;   // StatementMapping을 JSON으로 바꾼 것
    private Long declaredTotal;
    private Long importedTotal;
    private Integer importedCount;
    private String skipReason;
    private Long uploadedBy;
    private String uploaderName;
    private OffsetDateTime uploadedAt;

    public boolean isPreview() { return "PREVIEW".equals(status); }
    public boolean isImported() { return "IMPORTED".equals(status); }

    /** 명세서 합계와 등록한 금액의 차이. 합계를 입력하지 않았으면 null이다. */
    public Long getDifference() {
        return declaredTotal == null || importedTotal == null ? null : importedTotal - declaredTotal;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getIssuer() { return issuer; }
    public void setIssuer(String issuer) { this.issuer = issuer; }

    public String getOriginalName() { return originalName; }
    public void setOriginalName(String originalName) { this.originalName = originalName; }

    public String getStoredName() { return storedName; }
    public void setStoredName(String storedName) { this.storedName = storedName; }

    public String getSha256() { return sha256; }
    public void setSha256(String sha256) { this.sha256 = sha256; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getMapping() { return mapping; }
    public void setMapping(String mapping) { this.mapping = mapping; }

    public Long getDeclaredTotal() { return declaredTotal; }
    public void setDeclaredTotal(Long declaredTotal) { this.declaredTotal = declaredTotal; }

    public Long getImportedTotal() { return importedTotal; }
    public void setImportedTotal(Long importedTotal) { this.importedTotal = importedTotal; }

    public Integer getImportedCount() { return importedCount; }
    public void setImportedCount(Integer importedCount) { this.importedCount = importedCount; }

    public String getSkipReason() { return skipReason; }
    public void setSkipReason(String skipReason) { this.skipReason = skipReason; }

    public Long getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(Long uploadedBy) { this.uploadedBy = uploadedBy; }

    public String getUploaderName() { return uploaderName; }
    public void setUploaderName(String uploaderName) { this.uploaderName = uploaderName; }

    public OffsetDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(OffsetDateTime uploadedAt) { this.uploadedAt = uploadedAt; }
}