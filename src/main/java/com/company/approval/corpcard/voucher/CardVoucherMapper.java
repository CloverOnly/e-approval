package com.company.approval.corpcard.voucher;

import com.company.approval.document.DocumentStatus;
import com.company.approval.document.DocumentType;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CardVoucherMapper {

    /** 한 전표의 연결 상태. 연결한 적이 없으면 total이 0이다. */
    record Links(int total, int active, long amount, String payableAccount) {}

    record Reversal(Long documentId, Long originalDocumentId, String reason, DocumentStatus originalStatus, boolean discarded) {}

    record Payment(Long documentId, String issuer, LocalDate paidOn, long amount, String payableAccount, boolean discarded) {}

    /** 회계전표 목록 한 줄. kind는 CARD, PAYMENT, REVERSAL, OTHER 중 하나다. */
    record Row(Long id, String docNo, DocumentType docType, DocumentStatus status, String title, long totalAmount,
               Long writerId, String writerName, LocalDate writtenOn, String kind, int transactionCount, boolean released,
               Long reversalId) {

        public String getKindLabel() {
            return switch (kind) {
                case "CARD" -> "카드 사용";
                case "PAYMENT" -> "카드대금";
                case "REVERSAL" -> "취소 전표";
                default -> docType.getLabel();
            };
        }

        /** 올리기 전에는 버리고 다시 만들 수 있다. */
        public boolean isReleasable() {
            return !kind.equals("OTHER") && (status == DocumentStatus.DRAFT || status == DocumentStatus.REJECTED);
        }

        public boolean isReversible() {
            return (kind.equals("CARD") && !released || kind.equals("PAYMENT")) && status == DocumentStatus.APPROVED && reversalId == null;
        }
    }

    void insertLink(@Param("transactionId") Long transactionId, @Param("documentId") Long documentId,
                    @Param("payableAccount") String payableAccount);

    Links findLinks(@Param("documentId") Long documentId);

    /** 이 전표의 내역. 승인된 전표는 나중에 연결이 풀려도 그때의 내역을 보여준다. */
    List<Long> findTransactionIds(@Param("documentId") Long documentId);

    void release(@Param("documentId") Long documentId, @Param("reason") String reason);

    void insertReversal(@Param("documentId") Long documentId, @Param("originalId") Long originalId, @Param("reason") String reason);

    /** documentId가 취소 전표일 때 그 정보. */
    Reversal findReversal(@Param("documentId") Long documentId);

    /** 이 전표를 취소하는 전표의 번호. */
    Long findReversalOf(@Param("originalId") Long originalId);

    void insertPayment(@Param("p") Payment payment, @Param("userId") Long userId);

    Payment findPayment(@Param("documentId") Long documentId);

    void updatePayment(@Param("documentId") Long documentId, @Param("paidOn") LocalDate paidOn, @Param("amount") long amount);

    void discardPayment(@Param("documentId") Long documentId);

    void discardReversal(@Param("documentId") Long documentId);

    /** 카드 전표는 사용한 달, 카드대금은 나간 달, 나머지 전표는 전표일자의 달로 찾는다. */
    List<Row> search(@Param("month") LocalDate month);
}