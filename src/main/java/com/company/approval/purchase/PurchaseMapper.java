package com.company.approval.purchase;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/PurchaseMapper.xml에 있다. */
@Mapper
public interface PurchaseMapper {

    PurchaseForm findDetail(@Param("documentId") Long documentId);

    List<PurchaseItem> findItems(@Param("documentId") Long documentId);

    void insertDetail(@Param("documentId") Long documentId, @Param("form") PurchaseForm form);

    void insertItem(@Param("documentId") Long documentId, @Param("lineNo") int lineNo,
                    @Param("item") PurchaseItem item);

    void deleteItems(@Param("documentId") Long documentId);

    void deleteDetail(@Param("documentId") Long documentId);
}
