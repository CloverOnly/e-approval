package com.company.approval.corpcard;

import com.company.approval.document.DocumentStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

/** card_transactions 테이블 한 행. 아래쪽의 값은 목록에서 함께 읽는 다른 표의 내용이다. */
public class CardTransaction {

    private Long id;
    private Long cardId;
    private Long statementId;
    private int rowNo;
    private LocalDate usedOn;
    private String approvalNo;
    private TransactionKind kind;
    private Long originalId;
    private String merchantName;
    private String businessNo;
    private long amount;
    private Long supplyAmount;
    private Long vatAmount;
    private String vatSource;
    private String currency;
    private BigDecimal foreignAmount;
    private Long userId;
    private String purpose;
    private String vendorName;
    private String accountName;
    private EvidenceStatus evidenceStatus = EvidenceStatus.NONE;
    private String lostReason;
    private ProofStatus proofStatus = ProofStatus.UNKNOWN;
    private VatStatus vatStatus = VatStatus.UNKNOWN;
    private String dedupeKey;
    private int version;

    private String cardLabel;
    private String userName;
    private int evidenceCount;
    private boolean settled;            // 승인과 취소를 더하면 0원이고 전표도 없어 더 처리할 것이 없다
    private Long documentId;
    private String documentNo;
    private DocumentStatus documentStatus;
    private String requestKind;
    private String requestMessage;
    private String suggestedAccount;
    private String suggestedReason;

    public boolean isCanceled() { return kind != TransactionKind.APPROVAL; }

    /** 영수증이 있어야 하는 거래인지. 취소는 원래 거래의 영수증으로 확인한다. */
    public boolean isEvidenceNeeded() { return !isCanceled() && !settled; }

    /** 결재 중이거나 승인된 전표에 들어 있으면 영수증도 바꿀 수 없다. */
    public boolean isLocked() {
        return documentStatus != null && documentStatus != DocumentStatus.DRAFT && documentStatus != DocumentStatus.REJECTED;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCardId() { return cardId; }
    public void setCardId(Long cardId) { this.cardId = cardId; }

    public Long getStatementId() { return statementId; }
    public void setStatementId(Long statementId) { this.statementId = statementId; }

    public int getRowNo() { return rowNo; }
    public void setRowNo(int rowNo) { this.rowNo = rowNo; }

    public LocalDate getUsedOn() { return usedOn; }
    public void setUsedOn(LocalDate usedOn) { this.usedOn = usedOn; }

    public String getApprovalNo() { return approvalNo; }
    public void setApprovalNo(String approvalNo) { this.approvalNo = approvalNo; }

    public TransactionKind getKind() { return kind; }
    public void setKind(TransactionKind kind) { this.kind = kind; }

    public Long getOriginalId() { return originalId; }
    public void setOriginalId(Long originalId) { this.originalId = originalId; }

    public String getMerchantName() { return merchantName; }
    public void setMerchantName(String merchantName) { this.merchantName = merchantName; }

    public String getBusinessNo() { return businessNo; }
    public void setBusinessNo(String businessNo) { this.businessNo = businessNo; }

    public long getAmount() { return amount; }
    public void setAmount(long amount) { this.amount = amount; }

    public Long getSupplyAmount() { return supplyAmount; }
    public void setSupplyAmount(Long supplyAmount) { this.supplyAmount = supplyAmount; }

    public Long getVatAmount() { return vatAmount; }
    public void setVatAmount(Long vatAmount) { this.vatAmount = vatAmount; }

    public String getVatSource() { return vatSource; }
    public void setVatSource(String vatSource) { this.vatSource = vatSource; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public BigDecimal getForeignAmount() { return foreignAmount; }
    public void setForeignAmount(BigDecimal foreignAmount) { this.foreignAmount = foreignAmount; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getVendorName() { return vendorName; }
    public void setVendorName(String vendorName) { this.vendorName = vendorName; }

    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }

    public EvidenceStatus getEvidenceStatus() { return evidenceStatus; }
    public void setEvidenceStatus(EvidenceStatus evidenceStatus) { this.evidenceStatus = evidenceStatus; }

    public String getLostReason() { return lostReason; }
    public void setLostReason(String lostReason) { this.lostReason = lostReason; }

    public ProofStatus getProofStatus() { return proofStatus; }
    public void setProofStatus(ProofStatus proofStatus) { this.proofStatus = proofStatus; }

    public VatStatus getVatStatus() { return vatStatus; }
    public void setVatStatus(VatStatus vatStatus) { this.vatStatus = vatStatus; }

    public String getDedupeKey() { return dedupeKey; }
    public void setDedupeKey(String dedupeKey) { this.dedupeKey = dedupeKey; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }

    public String getCardLabel() { return cardLabel; }
    public void setCardLabel(String cardLabel) { this.cardLabel = cardLabel; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public int getEvidenceCount() { return evidenceCount; }
    public void setEvidenceCount(int evidenceCount) { this.evidenceCount = evidenceCount; }

    public boolean isSettled() { return settled; }
    public void setSettled(boolean settled) { this.settled = settled; }

    public Long getDocumentId() { return documentId; }
    public void setDocumentId(Long documentId) { this.documentId = documentId; }

    public String getDocumentNo() { return documentNo; }
    public void setDocumentNo(String documentNo) { this.documentNo = documentNo; }

    public DocumentStatus getDocumentStatus() { return documentStatus; }
    public void setDocumentStatus(DocumentStatus documentStatus) { this.documentStatus = documentStatus; }

    public String getRequestKind() { return requestKind; }
    public void setRequestKind(String requestKind) { this.requestKind = requestKind; }

    public String getRequestMessage() { return requestMessage; }
    public void setRequestMessage(String requestMessage) { this.requestMessage = requestMessage; }

    public String getSuggestedAccount() { return suggestedAccount; }
    public void setSuggestedAccount(String suggestedAccount) { this.suggestedAccount = suggestedAccount; }

    public String getSuggestedReason() { return suggestedReason; }
    public void setSuggestedReason(String suggestedReason) { this.suggestedReason = suggestedReason; }
}