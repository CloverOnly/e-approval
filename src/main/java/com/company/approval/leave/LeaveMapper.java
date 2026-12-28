package com.company.approval.leave;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/LeaveMapper.xml에 있다. */
@Mapper
public interface LeaveMapper {

    LeaveForm findDetail(@Param("documentId") Long documentId);

    void insertDetail(@Param("documentId") Long documentId, @Param("form") LeaveForm form);

    void deleteDetail(@Param("documentId") Long documentId);

    /** 아직 등록하지 않았으면 null이다. */
    BigDecimal findGrantedDays(@Param("userId") Long userId, @Param("year") int year);

    /** 연차에서 빠지는 휴가 일수를 문서 상태별로 더한다. */
    BigDecimal sumDays(@Param("userId") Long userId, @Param("year") int year, @Param("status") String status);

    List<LocalDate> findHolidaysBetween(@Param("start") LocalDate start, @Param("end") LocalDate end);

    List<Holiday> findHolidays();

    void saveHoliday(@Param("date") LocalDate date, @Param("name") String name);

    void deleteHoliday(@Param("date") LocalDate date);
}
