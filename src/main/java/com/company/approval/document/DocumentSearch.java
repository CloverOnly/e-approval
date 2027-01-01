package com.company.approval.document;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/** 문서함 검색 조건. */
public class DocumentSearch {

    public static final int PAGE_SIZE = 20;

    private DocumentType type;
    private DocumentStatus status;
    private String q;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;
    private int page;

    public int getOffset() {
        return page * PAGE_SIZE;
    }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = Math.max(0, Math.min(page, 100_000)); }

    public DocumentType getType() { return type; }
    public void setType(DocumentType type) { this.type = type; }

    public DocumentStatus getStatus() { return status; }
    public void setStatus(DocumentStatus status) { this.status = status; }

    public String getQ() { return q; }
    public void setQ(String q) { this.q = q; }

    public LocalDate getFrom() { return from; }
    public void setFrom(LocalDate from) { this.from = from; }

    public LocalDate getTo() { return to; }
    public void setTo(LocalDate to) { this.to = to; }
}
