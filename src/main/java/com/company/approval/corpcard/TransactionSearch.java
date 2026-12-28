package com.company.approval.corpcard;

import com.company.approval.document.DocumentStatus;
import com.company.approval.evidence.EvidenceKind;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.util.UriComponentsBuilder;

/** 카드 내역과 증빙 화면이 함께 쓰는 검색 조건. 비어 있는 조건은 쓰지 않는다. */
public class TransactionSearch {

    public static final int PAGE_SIZE = 100;

    /** 정렬할 수 있는 열. SQL에는 여기 있는 것만 들어간다. */
    public enum Sort { USED_ON, AMOUNT, MERCHANT, USER }

    @DateTimeFormat(pattern = "yyyy-MM")
    private YearMonth month;
    private Long userId;
    private boolean noUser;
    private String issuer;
    private Long cardId;
    private String merchant;
    private String account;
    private boolean noAccount;
    private EvidenceKind evidenceKind;
    private EvidenceStatus evidenceStatus;
    private boolean missingOnly;
    private Boolean hasVoucher;
    private DocumentStatus documentStatus;
    private TransactionCheck check;
    private Sort sort = Sort.USED_ON;
    private boolean desc = true;
    private int page;

    public LocalDate getFrom() { return month == null ? null : month.atDay(1); }
    public LocalDate getTo() { return month == null ? null : month.plusMonths(1).atDay(1); }
    public int getOffset() { return page * PAGE_SIZE; }

    /** 쪽이나 정렬을 바꿀 때 지금 검색 조건을 그대로 잇는 주소. */
    public String link(String path, Sort sort, boolean desc, int page) {
        UriComponentsBuilder uri = UriComponentsBuilder.fromPath(path);
        put(uri, "month", month);
        put(uri, "userId", userId);
        put(uri, "noUser", noUser ? true : null);
        put(uri, "issuer", issuer);
        put(uri, "cardId", cardId);
        put(uri, "merchant", merchant);
        put(uri, "account", account);
        put(uri, "noAccount", noAccount ? true : null);
        put(uri, "evidenceKind", evidenceKind);
        put(uri, "evidenceStatus", evidenceStatus);
        put(uri, "missingOnly", missingOnly ? true : null);
        put(uri, "hasVoucher", hasVoucher);
        put(uri, "documentStatus", documentStatus);
        put(uri, "check", check);
        put(uri, "sort", sort);
        put(uri, "desc", desc);
        put(uri, "page", page == 0 ? null : page);
        return uri.encode().build().toUriString();
    }

    /** 제목을 누르면 그 열로 정렬하고, 다시 누르면 순서를 뒤집는다. */
    public String sortLink(String path, String name) {
        Sort next = Sort.valueOf(name);
        return link(path, next, next != sort || !desc, 0);
    }

    public String pageLink(String path, int page) { return link(path, sort, desc, page); }

    private void put(UriComponentsBuilder uri, String name, Object value) {
        if (value != null) {
            uri.queryParam(name, "{" + name + "}").uriVariables(java.util.Map.of(name, value.toString()));
        }
    }

    public YearMonth getMonth() { return month; }
    public void setMonth(YearMonth month) { this.month = month; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public boolean isNoUser() { return noUser; }
    public void setNoUser(boolean noUser) { this.noUser = noUser; }

    public String getIssuer() { return issuer; }
    public void setIssuer(String issuer) { this.issuer = issuer; }

    public Long getCardId() { return cardId; }
    public void setCardId(Long cardId) { this.cardId = cardId; }

    public String getMerchant() { return merchant; }
    public void setMerchant(String merchant) { this.merchant = merchant; }

    public String getAccount() { return account; }
    public void setAccount(String account) { this.account = account; }

    public boolean isNoAccount() { return noAccount; }
    public void setNoAccount(boolean noAccount) { this.noAccount = noAccount; }

    public EvidenceKind getEvidenceKind() { return evidenceKind; }
    public void setEvidenceKind(EvidenceKind evidenceKind) { this.evidenceKind = evidenceKind; }

    public EvidenceStatus getEvidenceStatus() { return evidenceStatus; }
    public void setEvidenceStatus(EvidenceStatus evidenceStatus) { this.evidenceStatus = evidenceStatus; }

    public boolean isMissingOnly() { return missingOnly; }
    public void setMissingOnly(boolean missingOnly) { this.missingOnly = missingOnly; }

    public Boolean getHasVoucher() { return hasVoucher; }
    public void setHasVoucher(Boolean hasVoucher) { this.hasVoucher = hasVoucher; }

    public DocumentStatus getDocumentStatus() { return documentStatus; }
    public void setDocumentStatus(DocumentStatus documentStatus) { this.documentStatus = documentStatus; }

    public TransactionCheck getCheck() { return check; }
    public void setCheck(TransactionCheck check) { this.check = check; }

    public Sort getSort() { return sort; }
    public void setSort(Sort sort) { this.sort = sort == null ? Sort.USED_ON : sort; }

    public boolean isDesc() { return desc; }
    public void setDesc(boolean desc) { this.desc = desc; }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = Math.max(0, Math.min(page, 10_000)); }
}