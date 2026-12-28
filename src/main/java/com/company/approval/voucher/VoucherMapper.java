package com.company.approval.voucher;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 입금전표, 출금전표, 대체전표가 함께 쓴다. SQL은 resources/mapper/VoucherMapper.xml에 있다. */
@Mapper
public interface VoucherMapper {

    DepositForm findDeposit(@Param("documentId") Long documentId);

    PaymentForm findPayment(@Param("documentId") Long documentId);

    List<VoucherLine> findLines(@Param("documentId") Long documentId, @Param("side") String side);

    List<TransferRow> findTransferRows(@Param("documentId") Long documentId);

    void insertDetail(@Param("documentId") Long documentId, @Param("accountName") String accountName,
                      @Param("payee") String payee);

    void insertLine(@Param("documentId") Long documentId, @Param("side") String side,
                    @Param("lineNo") int lineNo, @Param("line") VoucherLine line);

    void deleteLines(@Param("documentId") Long documentId);

    void deleteDetail(@Param("documentId") Long documentId);
}
