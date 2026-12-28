package com.company.approval.settlement;

import com.company.approval.document.DocumentStatus;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

/** SQL은 resources/mapper/SettlementMapper.xml에 있다. 레코드의 칸 순서는 SELECT의 열 순서와 같아야 한다. */
@Mapper
public interface SettlementMapper {

    /** 카드 명세서로 등록한 거래. netAmount는 이어진 취소를 뺀 금액이고, transferNo는 이미 만든 대체전표다. */
    record Transaction(Long id, LocalDate usedOn, String merchantName, String cardLabel, Long userId, String userName,
                       Long amount, Long netAmount, Boolean approval, Integer receiptCount, Long transferId, String transferNo) {}

    /** 상신한 출금전표의 내역 한 줄. */
    record VoucherLine(Long documentId, String docNo, LocalDate writtenOn, DocumentStatus status, Integer lineNo,
                       String description, Long amount) {}

    record CardUser(Long id, String name) {}

    List<Transaction> findTransactions();

    List<VoucherLine> findPaymentLines();

    /** 법인카드에 담당자로 등록된 적이 있는 사람. */
    List<CardUser> findCardUsers();
}
