package com.company.approval.receipt;

import com.company.approval.user.User;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/ReceiptMapper.xml에 있다. */
@Mapper
public interface ReceiptMapper {

    List<Receipt> findByDocument(@Param("documentId") Long documentId);

    /** 접수하면 서명과 함께, 접수 단계에서 반려하면 서명 없이(null) 넣는다. */
    void insert(@Param("documentId") Long documentId, @Param("receiver") User receiver,
                @Param("signature") String signature, @Param("ip") String ip);

    void deleteByDocument(@Param("documentId") Long documentId);

    int countWaiting();

    /** 접수 권한이 있는 사람이 있는지. 없으면 접수 단계를 건너뛴다. */
    boolean existsReceiver();
}
