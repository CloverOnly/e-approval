package com.company.approval.settlement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

final class SettlementData {

    enum SourceKind {
        BANK("법인통장"), CARD("법인카드");

        private final String label;

        SourceKind(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    enum Category {
        BANK_REVIEW("출금 분류 대기"), EXPENSE("지출"), CARD_PAYMENT("카드대금 출금"),
        CARD_REFUND("카드 취소·환불"), DEPOSIT("통장 입금");

        private final String label;

        Category(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    enum EvidenceStatus {
        UNREVIEWED("증빙 확인 대기"), MATCHED("영수증 있음"), MISSING("영수증 없음"), NOT_REQUIRED("증빙 불필요");

        private final String label;

        EvidenceStatus(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    enum EvidenceType {
        CORPORATE_CARD("법인카드 전표"), CASH_RECEIPT("현금영수증(지출증빙)"), ELECTRONIC_INVOICE("전자세금계산서"),
        PAPER_INVOICE("종이세금계산서"), SIMPLE_RECEIPT("간이영수증"), PERSONAL_CARD("개인카드 전표"), OTHER("기타");

        private final String label;

        EvidenceType(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    enum PayMethod {
        CORPORATE_CARD("법인카드"), BANK_TRANSFER("계좌이체"), CASH("현금"), PERSONAL_CARD("개인카드"), OTHER("기타");

        private final String label;

        PayMethod(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    record Receipt(long id, LocalDate usedOn, String merchant, String businessNo, long supplyAmount, long taxAmount,
                   long totalAmount, String accountName, String purpose, PayMethod payMethod, EvidenceType evidenceType,
                   boolean keepOriginal, String ownerName) {}

    record EvidenceRule(EvidenceType type, boolean keepOriginal) {}

    record Source(long id, SourceKind kind, String name) {}

    record Mapping(int headerRow, int dateColumn, int descriptionColumn, int debitColumn, Integer creditColumn,
                   Integer referenceColumn, boolean creditPositive) {}

    record Transaction(long id, SourceKind kind, String sourceName, LocalDateTime occurredAt, String description,
                       long debit, long credit, Category category, EvidenceStatus evidenceStatus, Long receiptId) {
        public LocalDate getDay() { return occurredAt.toLocalDate(); }
    }

    record Summary(BigDecimal expense, BigDecimal excludedCardPayments, BigDecimal bankReviewAmount,
                   long bankReviewCount, long evidenceWaitingCount, long transactionCount) {}

    private SettlementData() {}
}
