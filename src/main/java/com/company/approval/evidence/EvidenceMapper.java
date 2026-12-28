package com.company.approval.evidence;

import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 지운 영수증은 어느 조회에도 나오지 않는다. */
@Mapper
public interface EvidenceMapper {

    void insert(Evidence evidence);

    Evidence findById(@Param("id") Long id);

    Evidence findByIdForUpdate(@Param("id") Long id);

    List<Evidence> findByTransaction(@Param("transactionId") Long transactionId);

    /** 아직 카드 내역과 이어지지 않은 영수증. ownerId가 null이면 모두 찾는다. */
    List<Evidence> findWaiting(@Param("ownerId") Long ownerId);

    /** 금액이 같고 날짜가 가까운, 아직 이어지지 않은 영수증. */
    List<Evidence> findCandidates(@Param("amount") long amount, @Param("usedOn") LocalDate usedOn, @Param("days") int days,
                                  @Param("ownerId") Long ownerId);

    /** 승인번호와 금액이 모두 같은 영수증. 사용자가 정해진 거래는 그 사람이 올린 것만 본다. */
    List<Evidence> findExact(@Param("approvalNo") String approvalNo, @Param("amount") long amount, @Param("ownerId") Long ownerId);

    /** 승인번호와 금액이 모두 같고 영수증이 아직 없는 거래. */
    List<Long> findExactTransactions(@Param("approvalNo") String approvalNo, @Param("amount") long amount,
                                     @Param("ownerId") Long ownerId);

    /** 이미 이어진 영수증이면 0이다. */
    int link(@Param("id") Long id, @Param("transactionId") Long transactionId, @Param("matchType") String matchType);

    void unlink(@Param("id") Long id);

    void remove(@Param("id") Long id, @Param("userId") Long userId, @Param("reason") String reason);

    int countByTransaction(@Param("transactionId") Long transactionId);

    void openRequest(@Param("transactionId") Long transactionId, @Param("kind") String kind, @Param("message") String message,
                     @Param("userId") Long userId);

    void resolveRequest(@Param("transactionId") Long transactionId);
}