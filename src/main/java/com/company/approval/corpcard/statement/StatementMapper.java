package com.company.approval.corpcard.statement;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface StatementMapper {

    /** 원본 한 줄. cells는 칸의 글자를 담은 JSON 배열이다. */
    record RawRow(int rowNo, String cells, String result, String message) {}

    void insert(CardStatement statement);

    void insertRow(@Param("statementId") Long statementId, @Param("rowNo") int rowNo, @Param("cells") String cells);

    List<CardStatement> findAll();

    CardStatement findById(@Param("id") Long id);

    CardStatement findByIdForUpdate(@Param("id") Long id);

    CardStatement findImported(@Param("sha256") String sha256);

    List<RawRow> findRows(@Param("statementId") Long statementId);

    void updateMapping(@Param("id") Long id, @Param("mapping") String mapping, @Param("declaredTotal") Long declaredTotal);

    void updateDeclaredTotal(@Param("id") Long id, @Param("declaredTotal") Long declaredTotal);

    void updateRow(@Param("statementId") Long statementId, @Param("rowNo") int rowNo, @Param("result") String result,
                   @Param("message") String message);

    void finish(@Param("id") Long id, @Param("total") long total, @Param("count") int count, @Param("skipReason") String skipReason);

    void cancel(@Param("id") Long id);

    /** 영수증, 전표, 요청이 붙었거나 사람이 고친 내역의 수. 0이어야 등록을 되돌릴 수 있다. */
    int countTouched(@Param("statementId") Long statementId);

    String findFormat(@Param("issuer") String issuer);

    void saveFormat(@Param("issuer") String issuer, @Param("mapping") String mapping);
}