package com.company.approval.corpcard;

import com.company.approval.document.DocumentStatus;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/TransactionMapper.xml에 있다. */
@Mapper
public interface TransactionMapper {

    /** 대시보드 숫자. 금액은 취소를 뺀 순액이다. */
    record Summary(long totalAmount, int totalCount, int submittedCount, int missingCount, long missingAmount,
                   int noVoucherCount, int approvedCount) {}

    record UserSummary(String userName, int neededCount, int submittedCount, int missingCount, long missingAmount) {}

    void insert(CardTransaction transaction);

    int delete(@Param("statementId") Long statementId);

    boolean existsKey(@Param("dedupeKey") String dedupeKey);

    CardTransaction findById(@Param("id") Long id);

    List<CardTransaction> findByIds(@Param("ids") List<Long> ids);

    /** 트랜잭션이 끝날 때까지 이 내역들을 다른 요청이 바꾸지 못하게 잠근다. 늘 id 순서로 잠근다. */
    List<Long> lock(@Param("ids") List<Long> ids);

    /** 연결된 전표의 상태. 전표 행도 함께 잠가 그사이 상신되지 않게 한다. */
    List<DocumentStatus> lockDocuments(@Param("id") Long id);

    List<CardTransaction> search(@Param("s") TransactionSearch search, @Param("limit") int limit);

    int count(@Param("s") TransactionSearch search);

    Summary summary(@Param("s") TransactionSearch search);

    List<UserSummary> summaryByUser(@Param("s") TransactionSearch search);

    List<CardTransaction> findOwn(@Param("userId") Long userId, @Param("missingOnly") boolean missingOnly,
                                  @Param("limit") int limit);

    int countOwnMissing(@Param("userId") Long userId);

    int countOwnRequests(@Param("userId") Long userId);

    LocalDate latestDay();

    /** 취소와 승인번호가 같은 원래 거래. 하나로 정해지지 않으면 여러 건이 나온다. */
    List<CardTransaction> findOriginals(@Param("cardId") Long cardId, @Param("approvalNo") String approvalNo,
                                        @Param("usedOn") LocalDate usedOn);

    /** 바꾼 행 수. 그사이 다른 사람이 고쳤으면 0이다. */
    int update(CardTransaction transaction);

    List<CardTransaction> findByStatement(@Param("statementId") Long statementId);
}