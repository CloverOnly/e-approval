package com.company.approval.trip;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/TripMapper.xml에 있다. */
@Mapper
public interface TripMapper {

    TripForm findDetail(@Param("documentId") Long documentId);

    List<TripExpense> findExpenses(@Param("documentId") Long documentId);

    void insertDetail(@Param("documentId") Long documentId, @Param("form") TripForm form);

    void insertExpense(@Param("documentId") Long documentId, @Param("lineNo") int lineNo,
                       @Param("line") TripExpense line);

    void deleteExpenses(@Param("documentId") Long documentId);

    void deleteDetail(@Param("documentId") Long documentId);
}
