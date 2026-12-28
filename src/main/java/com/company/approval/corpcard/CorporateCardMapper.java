package com.company.approval.corpcard;

import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CorporateCardMapper {

    record Holder(Long id, Long userId, String userName, LocalDate startedOn, LocalDate endedOn) {}

    List<CorporateCard> findAll();

    CorporateCard findById(@Param("id") Long id);

    CorporateCard findByIdForUpdate(@Param("id") Long id);

    void insert(CorporateCard card);

    void update(CorporateCard card);

    List<Holder> findHolders(@Param("cardId") Long cardId);

    /** 그날 카드를 담당한 사람. 없으면 null이다. */
    Long findHolderOn(@Param("cardId") Long cardId, @Param("day") LocalDate day);

    void endHolder(@Param("id") Long id, @Param("endedOn") LocalDate endedOn);

    void insertHolder(@Param("cardId") Long cardId, @Param("userId") Long userId, @Param("startedOn") LocalDate startedOn);
}