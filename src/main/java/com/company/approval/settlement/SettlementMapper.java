package com.company.approval.settlement;

import com.company.approval.document.DocumentStatus;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

/** SQL은 resources/mapper/SettlementMapper.xml에 있다. 레코드의 칸 순서는 SELECT의 열 순서와 같아야 한다. */
@Mapper
public interface SettlementMapper {

    /** 카드 명세서로 등록한 거래. netAmount는 이어진 취소를 뺀 금액이고, transferNo는 이미 만든 대체전표다.
     *  cardHolder는 법인카드 화면에서 입력한 카드 담당자(card_name)다. */
    record Transaction(Long id, LocalDate usedOn, String merchantName, String cardLabel, String cardHolder,
                       Long amount, Long netAmount, Boolean approval, Integer receiptCount, Long transferId, String transferNo) {}

    /** 상신한 출금전표의 내역 한 줄. */
    record VoucherLine(Long documentId, String docNo, LocalDate writtenOn, DocumentStatus status, Integer lineNo,
                       String description, Long amount) {}

    List<Transaction> findTransactions();

    List<VoucherLine> findPaymentLines();

    /** 등록한 법인카드의 카드 담당자. */
    List<String> findCardHolders();
}
