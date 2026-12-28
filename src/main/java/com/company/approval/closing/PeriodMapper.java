package com.company.approval.closing;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PeriodMapper {

    record MonthRow(LocalDate month, boolean closed, int transactionCount, long amount) {}

    record Event(LocalDate periodMonth, String action, String reason, String checkResult, String userName, OffsetDateTime createdAt) {}

    record StatementTotal(Long id, String issuer, String originalName, Long declaredTotal, Long importedTotal) {}

    record Decision(String docNo, String action, String userName, OffsetDateTime createdAt, String reason) {}

    record Line(String docNo, LocalDate writtenOn, String side, String accountName, String description, Long amount) {}

    record Export(Long id, boolean closed, String userName, OffsetDateTime createdAt) {}

    void createIfMissing(@Param("month") LocalDate month);

    /** 고치는 쪽의 잠금. 여럿이 함께 잡을 수 있다. */
    String lockShared(@Param("month") LocalDate month);

    /** 마감하는 쪽의 잠금. 고치는 중인 요청이 끝날 때까지 기다린다. */
    String lockAlone(@Param("month") LocalDate month);

    void changeStatus(@Param("month") LocalDate month, @Param("status") String status);

    boolean isClosed(@Param("month") LocalDate month);

    void insertEvent(@Param("month") LocalDate month, @Param("action") String action, @Param("reason") String reason,
                     @Param("checkResult") String checkResult, @Param("userId") Long userId);

    List<Event> findEvents(@Param("month") LocalDate month);

    /** 카드 내역이 있거나 마감한 적이 있는 달. 최근 달부터 나온다. */
    List<MonthRow> findMonths();

    /** 이 달의 내역이 들어 있는 명세서 중 합계를 쓰지 않았거나 등록한 합계와 다른 것. */
    List<StatementTotal> findUncheckedStatements(@Param("month") LocalDate month);

    /** 결재가 끝나지 않은 카드대금 전표와 취소 전표의 수. */
    int countOpenVouchers(@Param("month") LocalDate month);

    List<StatementTotal> findStatements(@Param("month") LocalDate month);

    List<Decision> findDecisions(@Param("ids") List<Long> documentIds);

    List<Line> findLines(@Param("ids") List<Long> documentIds);

    void insertExport(@Param("month") LocalDate month, @Param("closed") boolean closed, @Param("manifest") String manifest,
                      @Param("userId") Long userId);

    List<Export> findExports(@Param("month") LocalDate month);
}